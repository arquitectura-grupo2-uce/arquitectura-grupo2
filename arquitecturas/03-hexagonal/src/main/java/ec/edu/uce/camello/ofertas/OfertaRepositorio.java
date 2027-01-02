package ec.edu.uce.camello.ofertas;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import ec.edu.uce.camello.dominio.ofertas.Oferta;
import ec.edu.uce.camello.dominio.ofertas.Turno;

@Repository
public class OfertaRepositorio {

    private static final BigDecimal SEMANAS_DEL_MES = BigDecimal.valueOf(4);

    private static final String CONSULTA = """
            SELECT o.id, o.negocio_id, o.titulo, o.descripcion, o.categoria, o.tipo_turno, o.dia, o.fecha,
                   o.desde, o.hasta, o.pago_por_dia, o.forma_de_pago, o.estado, o.foto_url, o.publicada_en,
                   ARRAY(SELECT h.habilidad FROM oferta_habilidad h
                         WHERE h.oferta_id = o.id ORDER BY h.orden) AS habilidades,
                   ARRAY(SELECT t.descripcion FROM oferta_tarea t
                         WHERE t.oferta_id = o.id ORDER BY t.orden) AS tareas
            FROM oferta o
            """;

    private final JdbcTemplate jdbcTemplate;

    public OfertaRepositorio(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Oferta> consultarPublicadas() {
        return jdbcTemplate.query(CONSULTA + "WHERE o.estado = 'PUBLICADA' ORDER BY o.id", this::leerOferta);
    }

    public Optional<Oferta> buscarPorId(long ofertaId) {
        return jdbcTemplate.query(CONSULTA + "WHERE o.id = ?", this::leerOferta, ofertaId)
                .stream().findFirst();
    }

    public List<Oferta> buscarPorIds(Collection<Long> ofertaIds) {
        return jdbcTemplate.query(CONSULTA + "WHERE o.id = ANY (?)", this::leerOferta,
                (Object) ofertaIds.toArray(Long[]::new));
    }

    public List<Long> idsDelNegocio(long negocioId) {
        return jdbcTemplate.queryForList("SELECT id FROM oferta WHERE negocio_id = ?", Long.class, negocioId);
    }

    public long crear(long negocioId, ReglasDeOferta.OfertaValidada datos) {
        Long ofertaId = jdbcTemplate.queryForObject("""
                INSERT INTO oferta (
                    negocio_id, titulo, descripcion, categoria, tipo_turno, dia, fecha,
                    desde, hasta, pago_por_dia, forma_de_pago
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING id
                """, Long.class,
                negocioId,
                datos.titulo(),
                datos.descripcion(),
                datos.categoria(),
                datos.turno().tipo(),
                datos.turno().dia(),
                datos.turno().fecha(),
                datos.turno().desde(),
                datos.turno().hasta(),
                datos.pagoPorDia(),
                datos.formaDePago());
        for (int posicion = 0; posicion < datos.habilidades().size(); posicion++) {
            jdbcTemplate.update("""
                    INSERT INTO oferta_habilidad (oferta_id, habilidad, orden)
                    VALUES (?, ?, ?)
                    """, ofertaId, datos.habilidades().get(posicion), posicion + 1);
        }
        for (int posicion = 0; posicion < datos.tareas().size(); posicion++) {
            jdbcTemplate.update("""
                    INSERT INTO oferta_tarea (oferta_id, orden, descripcion)
                    VALUES (?, ?, ?)
                    """, ofertaId, posicion + 1, datos.tareas().get(posicion));
        }
        return ofertaId;
    }

    public List<Oferta> listarDelNegocio(long negocioId, int pagina, int tamano) {
        return jdbcTemplate.query(CONSULTA + """
                WHERE o.negocio_id = ?
                ORDER BY o.publicada_en DESC, o.id DESC
                LIMIT ? OFFSET ?
                """, this::leerOferta, negocioId, tamano, (long) pagina * tamano);
    }

    public int contarDelNegocio(long negocioId) {
        return jdbcTemplate.queryForObject(
                "SELECT count(*) FROM oferta WHERE negocio_id = ?", Integer.class, negocioId);
    }

    public void actualizarFoto(long ofertaId, String fotoUrl) {
        jdbcTemplate.update("UPDATE oferta SET foto_url = ? WHERE id = ?", fotoUrl, ofertaId);
    }

    /** Hace esperar a cualquier otra petición que quiera cambiar esta oferta. */
    public void bloquear(long ofertaId) {
        jdbcTemplate.queryForList("SELECT id FROM oferta WHERE id = ? FOR UPDATE", ofertaId);
    }

    public void cambiarEstado(long ofertaId, String estado) {
        jdbcTemplate.update("UPDATE oferta SET estado = ? WHERE id = ?", estado, ofertaId);
    }

    private Oferta leerOferta(ResultSet fila, int numero) throws SQLException {
        Turno turno = new Turno(
                fila.getString("tipo_turno"),
                fila.getString("dia"),
                fila.getObject("fecha", LocalDate.class),
                fila.getObject("desde", LocalTime.class),
                fila.getObject("hasta", LocalTime.class));
        BigDecimal pagoPorDia = fila.getBigDecimal("pago_por_dia");
        return new Oferta(
                fila.getLong("id"),
                fila.getString("estado"),
                fila.getLong("negocio_id"),
                null,
                null,
                fila.getString("titulo"),
                fila.getString("descripcion"),
                leerLista(fila, "tareas"),
                fila.getString("categoria"),
                leerLista(fila, "habilidades"),
                turno,
                pagoPorDia,
                turno.esDeUnSoloDia() ? null : pagoPorDia.multiply(SEMANAS_DEL_MES),
                fila.getString("forma_de_pago"),
                fila.getString("foto_url"),
                fila.getObject("publicada_en", OffsetDateTime.class).toInstant());
    }

    private static List<String> leerLista(ResultSet fila, String columna) throws SQLException {
        return List.of((String[]) fila.getArray(columna).getArray());
    }
}
