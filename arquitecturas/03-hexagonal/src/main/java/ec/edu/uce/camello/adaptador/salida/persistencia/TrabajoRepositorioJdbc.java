package ec.edu.uce.camello.adaptador.salida.persistencia;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.TrabajoRepositorio;
import ec.edu.uce.camello.dominio.postulaciones.EstadoDeTrabajo;
import ec.edu.uce.camello.dominio.postulaciones.TrabajoGuardado;

@Repository
public class TrabajoRepositorioJdbc implements TrabajoRepositorio {

    private static final String CONSULTA = """
            SELECT t.id, p.oferta_id, p.estudiante_id, t.estado, t.terminado_en
            FROM trabajo t
            JOIN postulacion p ON p.id = t.postulacion_id
            """;

    private static final String DEL_MAS_NUEVO = " ORDER BY t.creado_en DESC, t.id DESC";

    private final JdbcTemplate jdbcTemplate;

    public TrabajoRepositorioJdbc(@Qualifier("jdbcPostulaciones") JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public long crear(long postulacionId) {
        return jdbcTemplate.queryForObject(
                "INSERT INTO trabajo (postulacion_id) VALUES (?) RETURNING id", Long.class, postulacionId);
    }

    @Override
    public Optional<TrabajoGuardado> buscarPorId(long trabajoId) {
        return jdbcTemplate.query(CONSULTA + "WHERE t.id = ?", this::leerTrabajo, trabajoId)
                .stream().findFirst();
    }

    /** Hace esperar a cualquier otra petición que quiera cambiar este trabajo. */
    @Override
    public Optional<TrabajoGuardado> buscarParaCambiar(long trabajoId) {
        return jdbcTemplate.query(CONSULTA + "WHERE t.id = ? FOR UPDATE OF t", this::leerTrabajo, trabajoId)
                .stream().findFirst();
    }

    @Override
    public List<TrabajoGuardado> delEstudiante(long estudianteId) {
        return jdbcTemplate.query(CONSULTA + "WHERE p.estudiante_id = ?" + DEL_MAS_NUEVO,
                this::leerTrabajo, estudianteId);
    }

    @Override
    public List<TrabajoGuardado> deLasOfertas(List<Long> ofertaIds) {
        return jdbcTemplate.query(CONSULTA + "WHERE p.oferta_id = ANY (?)" + DEL_MAS_NUEVO,
                this::leerTrabajo, (Object) ofertaIds.toArray(Long[]::new));
    }

    @Override
    public void empezar(long trabajoId, Instant ahora) {
        jdbcTemplate.update("""
                UPDATE trabajo SET estado = 'EN_CURSO', iniciado_en = ? WHERE id = ?
                """, enUtc(ahora), trabajoId);
    }

    /** Un trabajo de un solo día no pasa por EN_CURSO, así que empieza y termina a la vez. */
    @Override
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

    /** Borra el trabajo solo si no ha empezado. Devuelve su id si lo pudo borrar. */
    @Override
    public Optional<Long> borrarSinEmpezar(long postulacionId) {
        return jdbcTemplate.queryForList("""
                DELETE FROM trabajo
                WHERE postulacion_id = ? AND estado = 'POR_EMPEZAR'
                RETURNING id
                """, Long.class, postulacionId).stream().findFirst();
    }
}
