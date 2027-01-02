package ec.edu.uce.camello.ofertas;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
class OfertaRepositorio {

    private static final BigDecimal SEMANAS_DEL_MES = BigDecimal.valueOf(4);

    private static final String CONSULTA = """
            SELECT o.id, o.negocio_id, o.titulo, o.descripcion, o.categoria, o.tipo_turno, o.dia, o.fecha,
                   o.desde, o.hasta, o.pago_por_dia, o.forma_de_pago, o.estado, o.foto_url, o.publicada_en
            FROM oferta o
            """;

    private final JdbcTemplate jdbcTemplate;

    public OfertaRepositorio(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Set<String> categoriasValidas() {
        return new HashSet<>(jdbcTemplate.queryForList("SELECT codigo FROM categoria", String.class));
    }

    public List<Oferta> consultarPublicadas() {
        return jdbcTemplate.query(CONSULTA + "WHERE o.estado = 'PUBLICADA' ORDER BY o.id", this::leerOferta);
    }

    public Optional<Oferta> buscarPorId(long ofertaId) {
        return jdbcTemplate.query(CONSULTA + "WHERE o.id = ?", this::leerOferta, ofertaId)
                .stream().findFirst();
    }

    public List<Oferta> buscarPorIds(Collection<Long> ofertaIds) {
        if (ofertaIds == null || ofertaIds.isEmpty()) {
            return List.of();
        }
        List<Long> unicos = ofertaIds.stream().distinct().toList();
        String marcadores = String.join(", ", Collections.nCopies(unicos.size(), "?"));
        return jdbcTemplate.query(
                CONSULTA + "WHERE o.id IN (" + marcadores + ") ORDER BY o.id",
                this::leerOferta,
                unicos.toArray());
    }

    public List<Long> idsDelNegocio(long negocioId) {
        return jdbcTemplate.queryForList(
                "SELECT id FROM oferta WHERE negocio_id = ? ORDER BY id", Long.class, negocioId);
    }

    public long crear(long negocioId, ReglasDeOferta.OfertaValidada datos) {
        KeyHolder llave = new GeneratedKeyHolder();
        jdbcTemplate.update(conexion -> {
            PreparedStatement sentencia = conexion.prepareStatement("""
                    INSERT INTO oferta (
                        negocio_id, titulo, descripcion, categoria, tipo_turno, dia, fecha,
                        desde, hasta, pago_por_dia, forma_de_pago
                    )
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, new String[] {"id"});
            sentencia.setLong(1, negocioId);
            sentencia.setString(2, datos.titulo());
            sentencia.setString(3, datos.descripcion());
            sentencia.setString(4, datos.categoria());
            sentencia.setString(5, datos.turno().tipo());
            sentencia.setString(6, datos.turno().dia());
            sentencia.setObject(7, datos.turno().fecha());
            sentencia.setObject(8, datos.turno().desde());
            sentencia.setObject(9, datos.turno().hasta());
            sentencia.setBigDecimal(10, datos.pagoPorDia());
            sentencia.setString(11, datos.formaDePago());
            return sentencia;
        }, llave);
        Number generado = llave.getKey();
        if (generado == null) {
            throw new IllegalStateException("La base no devolvió el id de la oferta.");
        }
        long ofertaId = generado.longValue();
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
        Integer total = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM oferta WHERE negocio_id = ?", Integer.class, negocioId);
        return total == null ? 0 : total;
    }

    public void actualizarFoto(long ofertaId, String fotoUrl) {
        jdbcTemplate.update("UPDATE oferta SET foto_url = ? WHERE id = ?", fotoUrl, ofertaId);
    }

    /** Hace esperar a cualquier otra petición que quiera cambiar esta oferta. */
    public void bloquear(long ofertaId) {
        jdbcTemplate.queryForList("SELECT id FROM oferta WHERE id = ? FOR UPDATE", Long.class, ofertaId);
    }

    public void cambiarEstado(long ofertaId, String estado) {
        jdbcTemplate.update("UPDATE oferta SET estado = ? WHERE id = ?", estado, ofertaId);
    }

    private Oferta leerOferta(ResultSet fila, int numero) throws SQLException {
        long ofertaId = fila.getLong("id");
        Turno turno = new Turno(
                fila.getString("tipo_turno"),
                fila.getString("dia"),
                fila.getObject("fecha", LocalDate.class),
                fila.getObject("desde", LocalTime.class),
                fila.getObject("hasta", LocalTime.class));
        BigDecimal pagoPorDia = fila.getBigDecimal("pago_por_dia");
        return new Oferta(
                ofertaId,
                fila.getString("estado"),
                fila.getLong("negocio_id"),
                null,
                null,
                fila.getString("titulo"),
                fila.getString("descripcion"),
                tareasDe(ofertaId),
                fila.getString("categoria"),
                habilidadesDe(ofertaId),
                turno,
                pagoPorDia,
                turno.esDeUnSoloDia() ? null : pagoPorDia.multiply(SEMANAS_DEL_MES),
                fila.getString("forma_de_pago"),
                fila.getString("foto_url"),
                fila.getObject("publicada_en", OffsetDateTime.class).toInstant());
    }

    private List<String> habilidadesDe(long ofertaId) {
        return jdbcTemplate.queryForList("""
                SELECT habilidad
                FROM oferta_habilidad
                WHERE oferta_id = ?
                ORDER BY orden
                """, String.class, ofertaId);
    }

    private List<String> tareasDe(long ofertaId) {
        return jdbcTemplate.queryForList("""
                SELECT descripcion
                FROM oferta_tarea
                WHERE oferta_id = ?
                ORDER BY orden
                """, String.class, ofertaId);
    }
}
