package ec.edu.uce.camello.postulaciones;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import ec.edu.uce.camello.compartido.Afinidad;

@Repository
public class PostulacionRepositorio {

    private static final String CONSULTA = """
            SELECT id, oferta_id, estudiante_id, estado, afinidad_habilidades, afinidad_experiencia,
                   afinidad_cercania, afinidad_gustos, enviada_en
            FROM postulacion
            """;

    private final JdbcTemplate jdbcTemplate;

    public PostulacionRepositorio(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public long crear(long ofertaId, long estudianteId, Afinidad afinidad) {
        KeyHolder llave = new GeneratedKeyHolder();
        jdbcTemplate.update(conexion -> {
            PreparedStatement sentencia = conexion.prepareStatement("""
                    INSERT INTO postulacion (
                        oferta_id, estudiante_id, afinidad_total, afinidad_habilidades,
                        afinidad_experiencia, afinidad_cercania, afinidad_gustos
                    )
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    """, new String[] {"id"});
            sentencia.setLong(1, ofertaId);
            sentencia.setLong(2, estudianteId);
            sentencia.setInt(3, afinidad.total());
            sentencia.setInt(4, afinidad.habilidades());
            sentencia.setInt(5, afinidad.experiencia());
            sentencia.setInt(6, afinidad.cercania());
            sentencia.setInt(7, afinidad.gustos());
            return sentencia;
        }, llave);
        Number id = llave.getKey();
        if (id == null) {
            throw new IllegalStateException("La base no devolvió el id de la postulación.");
        }
        return id.longValue();
    }

    public boolean yaPostulo(long ofertaId, long estudianteId) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject("""
                SELECT EXISTS (
                    SELECT 1 FROM postulacion WHERE oferta_id = ? AND estudiante_id = ?
                )
                """, Boolean.class, ofertaId, estudianteId));
    }

    public Optional<Postulacion> buscarPorId(long postulacionId) {
        return jdbcTemplate.query(CONSULTA + "WHERE id = ?", this::leerPostulacion, postulacionId)
                .stream().findFirst();
    }

    /** Bloquea la fila de la postulación hasta que termine la transacción. */
    public Optional<Postulacion> buscarParaCambiar(long postulacionId) {
        jdbcTemplate.queryForList("SELECT id FROM postulacion WHERE id = ? FOR UPDATE",
                Long.class, postulacionId);
        return buscarPorId(postulacionId);
    }

    /**
     * Bloquea todas las postulaciones del estudiante hasta que termine la
     * transacción, en un orden fijo para evitar interbloqueos. Así dos negocios
     * que aceptan al mismo estudiante a la vez se atienden de uno en uno y el
     * segundo revisa el horario ya actualizado.
     */
    public void bloquearDeEstudiante(long estudianteId) {
        jdbcTemplate.queryForList("""
                SELECT id FROM postulacion WHERE estudiante_id = ? ORDER BY id FOR UPDATE
                """, Long.class, estudianteId);
    }

    public List<Postulacion> enviadasPor(long estudianteId) {
        return jdbcTemplate.query(CONSULTA + "WHERE estudiante_id = ? ORDER BY enviada_en DESC, id DESC",
                this::leerPostulacion, estudianteId);
    }

    public List<Postulacion> recibidasEn(long ofertaId) {
        return jdbcTemplate.query(CONSULTA + "WHERE oferta_id = ? ORDER BY afinidad_total DESC, id",
                this::leerPostulacion, ofertaId);
    }

    public void cambiarEstado(long postulacionId, EstadoDePostulacion estado) {
        jdbcTemplate.update("UPDATE postulacion SET estado = ? WHERE id = ?", estado.name(), postulacionId);
    }

    private Postulacion leerPostulacion(ResultSet fila, int numero) throws SQLException {
        return new Postulacion(
                fila.getLong("id"),
                fila.getLong("oferta_id"),
                fila.getLong("estudiante_id"),
                EstadoDePostulacion.valueOf(fila.getString("estado")),
                new Afinidad(
                        fila.getInt("afinidad_habilidades"),
                        fila.getInt("afinidad_experiencia"),
                        fila.getInt("afinidad_cercania"),
                        fila.getInt("afinidad_gustos")),
                fila.getObject("enviada_en", OffsetDateTime.class).toInstant());
    }
}
