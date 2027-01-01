package ec.edu.uce.camello.adaptador.salida.persistencia;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.HorarioAceptadoRepositorio;
import ec.edu.uce.camello.dominio.emparejamiento.Bloque;
import ec.edu.uce.camello.dominio.emparejamiento.Dia;
import ec.edu.uce.camello.dominio.ofertas.Turno;

@Repository
public class HorarioAceptadoRepositorioJdbc implements HorarioAceptadoRepositorio {

    private static final int ESPACIO_OFERTA = 1;
    private static final int ESPACIO_ESTUDIANTE = 2;

    private final JdbcTemplate jdbcTemplate;

    public HorarioAceptadoRepositorioJdbc(@Qualifier("jdbcPostulaciones") JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** Siempre bloquea primero la oferta y luego el estudiante para evitar interbloqueos. */
    @Override
    public void bloquearOfertaYEstudiante(long ofertaId, long estudianteId) {
        bloquear(ESPACIO_OFERTA, ofertaId);
        bloquear(ESPACIO_ESTUDIANTE, estudianteId);
    }

    @Override
    public void bloquearOferta(long ofertaId) {
        bloquear(ESPACIO_OFERTA, ofertaId);
    }

    @Override
    public List<Bloque> bloquesDe(long estudianteId) {
        return jdbcTemplate.query("""
                SELECT dia, fecha, desde, hasta
                FROM horario_aceptado
                WHERE estudiante_id = ?
                """, (fila, numero) -> {
            LocalDate fecha = fila.getObject("fecha", LocalDate.class);
            LocalTime desde = fila.getObject("desde", LocalTime.class);
            LocalTime hasta = fila.getObject("hasta", LocalTime.class);
            return fecha != null
                    ? new Bloque(fecha, desde, hasta)
                    : new Bloque(Dia.valueOf(fila.getString("dia")).deLaSemana(), desde, hasta);
        }, estudianteId);
    }

    @Override
    public void guardar(long trabajoId, long estudianteId, Turno turno) {
        jdbcTemplate.update("""
                INSERT INTO horario_aceptado (
                    trabajo_id, estudiante_id, tipo_turno, dia, fecha, desde, hasta
                )
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, trabajoId, estudianteId, turno.tipo(), turno.dia(), turno.fecha(),
                turno.desde(), turno.hasta());
    }

    @Override
    public void borrar(long trabajoId) {
        jdbcTemplate.update("DELETE FROM horario_aceptado WHERE trabajo_id = ?", trabajoId);
    }

    private void bloquear(int espacio, long clave) {
        jdbcTemplate.query("SELECT pg_advisory_xact_lock(?, ?)", fila -> null, espacio, aInt32(clave));
    }

    private static int aInt32(long valor) {
        return (int) (valor ^ (valor >>> 32));
    }
}
