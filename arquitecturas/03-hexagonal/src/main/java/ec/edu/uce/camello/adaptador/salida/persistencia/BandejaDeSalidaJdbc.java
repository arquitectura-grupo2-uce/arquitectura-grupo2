package ec.edu.uce.camello.adaptador.salida.persistencia;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.entrada.ReservarHorario;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.BandejaDeSalida;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.GestionDeOfertas;
import ec.edu.uce.camello.dominio.ofertas.Oferta;
import ec.edu.uce.camello.dominio.ofertas.Turno;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class BandejaDeSalidaJdbc implements BandejaDeSalida {

    private static final Logger registro = LoggerFactory.getLogger(BandejaDeSalidaJdbc.class);
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final int ESPACIO_PUBLICADOR = 3;
    private static final int CLAVE_PUBLICADOR = 1;
    private static final String POSTULACION_ACEPTADA = "POSTULACION_ACEPTADA";
    private static final String ELECCION_DESHECHA = "ELECCION_DESHECHA";
    private static final String TRABAJO_TERMINADO = "TRABAJO_TERMINADO";

    private final JdbcTemplate jdbcTemplate;
    private final GestionDeOfertas ofertas;
    private final ReservarHorario horario;
    private final Clock reloj;
    private final JsonMapper json = JsonMapper.builder().build();

    public BandejaDeSalidaJdbc(
            @Qualifier("jdbcPostulaciones") JdbcTemplate jdbcTemplate,
            GestionDeOfertas ofertas,
            ReservarHorario horario,
            Clock reloj) {
        this.jdbcTemplate = jdbcTemplate;
        this.ofertas = ofertas;
        this.horario = horario;
        this.reloj = reloj;
    }

    @Override
    public void registrarAceptacion(
            long ofertaId, long estudianteId, long trabajoId, String titulo, Turno turno) {
        Map<String, Object> carga = new LinkedHashMap<>();
        carga.put("ofertaId", ofertaId);
        carga.put("estudianteId", estudianteId);
        carga.put("trabajoId", trabajoId);
        carga.put("titulo", titulo);
        carga.put("tipoTurno", turno.tipo());
        if (turno.dia() != null) {
            carga.put("dia", turno.dia());
        }
        if (turno.fecha() != null) {
            carga.put("fecha", turno.fecha().toString());
        }
        carga.put("desde", turno.desde().format(HORA));
        carga.put("hasta", turno.hasta().format(HORA));
        insertar(ofertaId, POSTULACION_ACEPTADA, carga);
    }

    @Override
    public void registrarDeshacer(long ofertaId, long trabajoId) {
        Map<String, Object> carga = new LinkedHashMap<>();
        carga.put("ofertaId", ofertaId);
        carga.put("trabajoId", trabajoId);
        insertar(ofertaId, ELECCION_DESHECHA, carga);
    }

    @Override
    public void registrarTerminado(
            long ofertaId, long estudianteId, long trabajoId, String categoria) {
        Map<String, Object> carga = new LinkedHashMap<>();
        carga.put("ofertaId", ofertaId);
        carga.put("estudianteId", estudianteId);
        carga.put("trabajoId", trabajoId);
        carga.put("categoria", categoria);
        insertar(ofertaId, TRABAJO_TERMINADO, carga);
    }

    /** Intenta entregar de inmediato tras confirmar; si otra instancia publica o falla, reintenta luego. */
    @Override
    public void intentarEntregar() {
        try {
            publicarPendientes();
        } catch (RuntimeException error) {
            registro.warn("Falló el envío inmediato de la bandeja de salida; se reintentará luego", error);
        }
    }

    @Scheduled(fixedDelayString = "${camello.bandeja.reintento-ms:5000}")
    public void reintentarPendientes() {
        try {
            publicarPendientes();
        } catch (RuntimeException error) {
            registro.warn("Error al procesar la bandeja de salida programada", error);
        }
    }

    /** Usa una sola conexión para el candado y toda la cola, evitando agotar el pool bajo concurrencia. */
    public void publicarPendientes() {
        jdbcTemplate.execute((ConnectionCallback<Void>) conexion -> {
            if (!intentarTomarCandado(conexion)) {
                return null;
            }
            try {
                Set<Long> ofertasBloqueadas = new HashSet<>();
                int entregados;
                do {
                    entregados = procesarPasada(conexion, ofertasBloqueadas);
                } while (entregados > 0);
            } finally {
                soltarCandado(conexion);
            }
            return null;
        });
    }

    private int procesarPasada(Connection conexion, Set<Long> ofertasBloqueadas) throws SQLException {
        List<EventoPendiente> pendientes = consultarPendientes(conexion);
        Instant ahora = reloj.instant();
        int entregados = 0;

        for (EventoPendiente evento : pendientes) {
            if (ofertasBloqueadas.contains(evento.ofertaId())) {
                continue;
            }
            if (evento.proximoIntento().isAfter(ahora)) {
                // Un evento atrasado de esta oferta frena los posteriores de la misma oferta, no los de otras.
                ofertasBloqueadas.add(evento.ofertaId());
                continue;
            }
            try {
                entregar(evento);
                marcarPublicado(conexion, evento.id(), reloj.instant());
                entregados++;
            } catch (RuntimeException | SQLException error) {
                // También un SQLException de marcarPublicado (por ejemplo, un trigger que falle)
                // cuenta como fallo de entrega: se registra y no frena a las demás ofertas.
                Instant proximo = reloj.instant().plus(esperaParaReintento(evento.intentos()));
                String detalle = error.getMessage() == null
                        ? error.getClass().getSimpleName()
                        : error.getMessage();
                registrarFallo(conexion, evento.id(), proximo, detalle);
                ofertasBloqueadas.add(evento.ofertaId());
                registro.warn("No se pudo entregar evento {} ({}); se reintentará luego",
                        evento.id(), evento.tipo(), error);
            }
        }
        return entregados;
    }

    private static List<EventoPendiente> consultarPendientes(Connection conexion) throws SQLException {
        String sql = """
                SELECT id, oferta_id, tipo, carga, intentos, proximo_intento
                FROM evento_saliente
                WHERE publicado_en IS NULL
                ORDER BY id ASC
                """;
        List<EventoPendiente> lista = new ArrayList<>();
        try (PreparedStatement consulta = conexion.prepareStatement(sql);
                ResultSet fila = consulta.executeQuery()) {
            while (fila.next()) {
                lista.add(new EventoPendiente(
                        fila.getLong("id"),
                        fila.getLong("oferta_id"),
                        fila.getString("tipo"),
                        fila.getString("carga"),
                        fila.getInt("intentos"),
                        fila.getObject("proximo_intento", OffsetDateTime.class).toInstant()));
            }
        }
        return lista;
    }

    private static void marcarPublicado(Connection conexion, long eventoId, Instant publicadoEn)
            throws SQLException {
        try (PreparedStatement sentencia = conexion.prepareStatement(
                "UPDATE evento_saliente SET publicado_en = ? WHERE id = ?")) {
            sentencia.setObject(1, enUtc(publicadoEn));
            sentencia.setLong(2, eventoId);
            sentencia.executeUpdate();
        }
    }

    private static void registrarFallo(
            Connection conexion, long eventoId, Instant proximoIntento, String detalle)
            throws SQLException {
        String sql = """
                UPDATE evento_saliente
                SET intentos = intentos + 1, proximo_intento = ?, ultimo_error = ?
                WHERE id = ?
                """;
        try (PreparedStatement sentencia = conexion.prepareStatement(sql)) {
            sentencia.setObject(1, enUtc(proximoIntento));
            sentencia.setString(2, detalle);
            sentencia.setLong(3, eventoId);
            sentencia.executeUpdate();
        }
    }

    private void entregar(EventoPendiente evento) {
        JsonNode nodo = json.readTree(evento.carga());
        switch (evento.tipo()) {
            case POSTULACION_ACEPTADA -> {
                long ofertaId = nodo.get("ofertaId").asLong();
                long estudianteId = nodo.get("estudianteId").asLong();
                long trabajoId = nodo.get("trabajoId").asLong();
                String titulo = nodo.get("titulo").asString();
                Turno turno = new Turno(
                        nodo.get("tipoTurno").asString(),
                        nodo.hasNonNull("dia") ? nodo.get("dia").asString() : null,
                        nodo.hasNonNull("fecha") ? LocalDate.parse(nodo.get("fecha").asString()) : null,
                        LocalTime.parse(nodo.get("desde").asString()),
                        LocalTime.parse(nodo.get("hasta").asString()));
                Oferta resumen = new Oferta(
                        ofertaId, Oferta.PUBLICADA, 0L, null, null, titulo,
                        null, List.of(), null, List.of(), turno,
                        null, null, null, null, null);
                horario.ocuparHorario(estudianteId, trabajoId, resumen);
                ofertas.cerrarOferta(ofertaId);
            }
            case ELECCION_DESHECHA -> {
                long ofertaId = nodo.get("ofertaId").asLong();
                long trabajoId = nodo.get("trabajoId").asLong();
                horario.liberarHorario(trabajoId);
                ofertas.reabrirOferta(ofertaId);
            }
            case TRABAJO_TERMINADO -> {
                long estudianteId = nodo.get("estudianteId").asLong();
                long trabajoId = nodo.get("trabajoId").asLong();
                String categoria = nodo.get("categoria").asString();
                horario.registrarTrabajoTerminado(estudianteId, trabajoId, categoria);
            }
            default -> throw new IllegalStateException("Tipo de evento desconocido: " + evento.tipo());
        }
    }

    private void insertar(long ofertaId, String tipo, Map<String, Object> carga) {
        Instant ahora = reloj.instant();
        jdbcTemplate.update("""
                INSERT INTO evento_saliente (oferta_id, tipo, carga, creado_en, proximo_intento)
                VALUES (?, ?, ?, ?, ?)
                """, ofertaId, tipo, json.writeValueAsString(carga), enUtc(ahora), enUtc(ahora));
    }

    private static Duration esperaParaReintento(int intentosPrevios) {
        long segundos = Math.min(60L, 5L * (1L << Math.min(intentosPrevios, 4)));
        return Duration.ofSeconds(segundos);
    }

    private static boolean intentarTomarCandado(Connection conexion) throws SQLException {
        try (PreparedStatement consulta = conexion.prepareStatement("SELECT pg_try_advisory_lock(?, ?)")) {
            consulta.setInt(1, ESPACIO_PUBLICADOR);
            consulta.setInt(2, CLAVE_PUBLICADOR);
            try (ResultSet fila = consulta.executeQuery()) {
                return fila.next() && fila.getBoolean(1);
            }
        }
    }

    private static void soltarCandado(Connection conexion) throws SQLException {
        try (PreparedStatement consulta = conexion.prepareStatement("SELECT pg_advisory_unlock(?, ?)")) {
            consulta.setInt(1, ESPACIO_PUBLICADOR);
            consulta.setInt(2, CLAVE_PUBLICADOR);
            consulta.execute();
        }
    }

    private static OffsetDateTime enUtc(Instant instante) {
        return OffsetDateTime.ofInstant(instante, ZoneOffset.UTC);
    }

    private record EventoPendiente(
            long id, long ofertaId, String tipo, String carga, int intentos, Instant proximoIntento) {
    }
}
