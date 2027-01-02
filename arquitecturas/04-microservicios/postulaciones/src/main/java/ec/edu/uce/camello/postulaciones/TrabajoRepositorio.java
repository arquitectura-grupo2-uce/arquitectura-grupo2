package ec.edu.uce.camello.postulaciones;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class TrabajoRepositorio {

    private static final String CONSULTA = """
            SELECT t.id, p.oferta_id, p.estudiante_id, t.estado, t.terminado_en
            FROM trabajo t
            JOIN postulacion p ON p.id = t.postulacion_id
            """;

    private static final String DEL_MAS_NUEVO = " ORDER BY t.creado_en DESC, t.id DESC";

    private final JdbcTemplate jdbcTemplate;

    public TrabajoRepositorio(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public long crear(long postulacionId) {
        KeyHolder llave = new GeneratedKeyHolder();
        jdbcTemplate.update(conexion -> {
            PreparedStatement sentencia = conexion.prepareStatement(
                    "INSERT INTO trabajo (postulacion_id) VALUES (?)", new String[] {"id"});
            sentencia.setLong(1, postulacionId);
            return sentencia;
        }, llave);
        Number id = llave.getKey();
        if (id == null) {
            throw new IllegalStateException("La base no devolvió el id del trabajo.");
        }
        return id.longValue();
    }

    public Optional<TrabajoGuardado> buscarPorId(long trabajoId) {
        return jdbcTemplate.query(CONSULTA + "WHERE t.id = ?", this::leerTrabajo, trabajoId)
                .stream().findFirst();
    }

    public Optional<TrabajoGuardado> buscarPorPostulacion(long postulacionId) {
        return jdbcTemplate.query(CONSULTA + "WHERE t.postulacion_id = ?", this::leerTrabajo, postulacionId)
                .stream().findFirst();
    }

    /** Bloquea la fila del trabajo hasta que termine la transacción. */
    public Optional<TrabajoGuardado> buscarParaCambiar(long trabajoId) {
        jdbcTemplate.queryForList("SELECT id FROM trabajo WHERE id = ? FOR UPDATE",
                Long.class, trabajoId);
        return buscarPorId(trabajoId);
    }

    public List<TrabajoGuardado> delEstudiante(long estudianteId) {
        return jdbcTemplate.query(CONSULTA + "WHERE p.estudiante_id = ?" + DEL_MAS_NUEVO,
                this::leerTrabajo, estudianteId);
    }

    public List<TrabajoGuardado> deLasOfertas(List<Long> ofertaIds) {
        if (ofertaIds.isEmpty()) {
            return List.of();
        }
        String marcadores = ofertaIds.stream().map(id -> "?").collect(Collectors.joining(", "));
        return jdbcTemplate.query(
                CONSULTA + "WHERE p.oferta_id IN (" + marcadores + ")" + DEL_MAS_NUEVO,
                this::leerTrabajo,
                ofertaIds.stream().map(id -> (Object) id).toArray());
    }

    public void empezar(long trabajoId, Instant ahora) {
        jdbcTemplate.update("""
                UPDATE trabajo SET estado = 'EN_CURSO', iniciado_en = ? WHERE id = ?
                """, enUtc(ahora), trabajoId);
    }

    /** Un trabajo de un solo día no pasa por EN_CURSO, así que empieza y termina a la vez. */
    public void terminar(long trabajoId, Instant ahora) {
        jdbcTemplate.update("""
                UPDATE trabajo
                SET estado = 'TERMINADO', iniciado_en = COALESCE(iniciado_en, ?), terminado_en = ?
                WHERE id = ?
                """, enUtc(ahora), enUtc(ahora), trabajoId);
    }

    private TrabajoGuardado leerTrabajo(ResultSet fila, int numero) throws SQLException {
        OffsetDateTime terminadoEn = fila.getObject("terminado_en", OffsetDateTime.class);
        return new TrabajoGuardado(
                fila.getLong("id"),
                fila.getLong("oferta_id"),
                fila.getLong("estudiante_id"),
                EstadoDeTrabajo.valueOf(fila.getString("estado")),
                terminadoEn == null ? null : terminadoEn.toInstant());
    }

    private static OffsetDateTime enUtc(Instant instante) {
        return instante.atOffset(ZoneOffset.UTC);
    }

    /** Borra el trabajo solo si no ha empezado. Devuelve si lo pudo borrar. */
    public boolean borrarSinEmpezar(long postulacionId) {
        return jdbcTemplate.update("""
                DELETE FROM trabajo
                WHERE postulacion_id = ? AND estado = 'POR_EMPEZAR'
                """, postulacionId) == 1;
    }
}
