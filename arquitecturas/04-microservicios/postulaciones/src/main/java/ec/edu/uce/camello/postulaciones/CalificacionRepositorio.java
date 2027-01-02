package ec.edu.uce.camello.postulaciones;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import ec.edu.uce.camello.cuentas.dominio.Rol;

@Repository
public class CalificacionRepositorio {

    private static final String CONSULTA = """
            SELECT c.id, p.oferta_id, p.estudiante_id, c.autor, c.periodo, c.nota, c.comentario,
                   c.enviada_en
            FROM calificacion c
            JOIN trabajo t ON t.id = c.trabajo_id
            JOIN postulacion p ON p.id = t.postulacion_id
            """;

    private static final String VISIBLES_DEL_MAS_NUEVO = """
             AND EXISTS (
                SELECT 1 FROM calificacion otra
                WHERE otra.trabajo_id = c.trabajo_id
                  AND otra.periodo = c.periodo
                  AND otra.autor <> c.autor
            )
            ORDER BY c.enviada_en DESC, c.id DESC
            """;

    private final JdbcTemplate jdbcTemplate;

    public CalificacionRepositorio(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void crear(long trabajoId, Rol autor, String periodo, CalificacionNueva nueva, Instant ahora) {
        KeyHolder llave = new GeneratedKeyHolder();
        jdbcTemplate.update(conexion -> {
            PreparedStatement sentencia = conexion.prepareStatement("""
                    INSERT INTO calificacion (trabajo_id, autor, periodo, nota, comentario, enviada_en)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """, new String[] {"id"});
            sentencia.setLong(1, trabajoId);
            sentencia.setString(2, autor.name());
            sentencia.setString(3, periodo);
            sentencia.setInt(4, nueva.nota());
            sentencia.setString(5, nueva.comentario());
            sentencia.setObject(6, ahora.atOffset(ZoneOffset.UTC));
            return sentencia;
        }, llave);
        Number id = llave.getKey();
        if (id == null) {
            throw new IllegalStateException("La base no devolvió el id de la calificación.");
        }
        for (Etiqueta etiqueta : nueva.etiquetas()) {
            jdbcTemplate.update("""
                    INSERT INTO calificacion_etiqueta (calificacion_id, etiqueta) VALUES (?, ?)
                    """, id.longValue(), etiqueta.name());
        }
    }

    public boolean yaCalifico(long trabajoId, Rol autor, String periodo) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject("""
                SELECT EXISTS (
                    SELECT 1 FROM calificacion WHERE trabajo_id = ? AND autor = ? AND periodo = ?
                )
                """, Boolean.class, trabajoId, autor.name(), periodo));
    }

    public List<CalificacionGuardada> delTrabajo(long trabajoId) {
        return consultar(CONSULTA + "WHERE t.id = ? ORDER BY c.periodo DESC", trabajoId);
    }

    /** Cuántas de las dos partes ya calificaron ese periodo de un trabajo. */
    public int autoresEnPeriodo(long trabajoId, String periodo) {
        Integer total = jdbcTemplate.queryForObject("""
                SELECT count(DISTINCT autor) FROM calificacion
                WHERE trabajo_id = ? AND periodo = ?
                """, Integer.class, trabajoId, periodo);
        return total == null ? 0 : total;
    }

    public List<CalificacionGuardada> visiblesDelEstudiante(long estudianteId) {
        return consultar(
                CONSULTA + "WHERE p.estudiante_id = ? AND c.autor = 'EMPLEADOR'" + VISIBLES_DEL_MAS_NUEVO,
                estudianteId);
    }

    public List<CalificacionGuardada> visiblesDeLasOfertas(List<Long> ofertaIds) {
        if (ofertaIds.isEmpty()) {
            return List.of();
        }
        String marcadores = ofertaIds.stream().map(id -> "?").collect(Collectors.joining(", "));
        List<Object> argumentos = new ArrayList<>(ofertaIds);
        return consultar(
                CONSULTA + "WHERE p.oferta_id IN (" + marcadores + ") AND c.autor = 'ESTUDIANTE'"
                        + VISIBLES_DEL_MAS_NUEVO,
                argumentos.toArray());
    }

    private List<CalificacionGuardada> consultar(String sql, Object... argumentos) {
        List<FilaCalificacion> filas = jdbcTemplate.query(sql, (fila, numero) -> leerFila(fila), argumentos);
        if (filas.isEmpty()) {
            return List.of();
        }
        Map<Long, List<Etiqueta>> etiquetas = etiquetasDe(
                filas.stream().map(FilaCalificacion::id).toList());
        return filas.stream()
                .map(fila -> new CalificacionGuardada(
                        fila.ofertaId(),
                        fila.estudianteId(),
                        fila.autor(),
                        fila.periodo(),
                        fila.nota(),
                        etiquetas.getOrDefault(fila.id(), List.of()),
                        fila.comentario(),
                        fila.enviadaEn()))
                .toList();
    }

    private Map<Long, List<Etiqueta>> etiquetasDe(List<Long> calificacionIds) {
        String marcadores = calificacionIds.stream().map(id -> "?").collect(Collectors.joining(", "));
        Map<Long, List<Etiqueta>> porCalificacion = new HashMap<>();
        jdbcTemplate.query("""
                SELECT calificacion_id, etiqueta
                FROM calificacion_etiqueta
                WHERE calificacion_id IN (""" + " " + marcadores + """
                )
                ORDER BY etiqueta
                """, fila -> {
            porCalificacion.computeIfAbsent(fila.getLong("calificacion_id"), clave -> new ArrayList<>())
                    .add(Etiqueta.valueOf(fila.getString("etiqueta")));
        }, calificacionIds.toArray());
        return porCalificacion;
    }

    private static FilaCalificacion leerFila(ResultSet fila) throws SQLException {
        return new FilaCalificacion(
                fila.getLong("id"),
                fila.getLong("oferta_id"),
                fila.getLong("estudiante_id"),
                Rol.valueOf(fila.getString("autor")),
                fila.getString("periodo"),
                fila.getInt("nota"),
                fila.getString("comentario"),
                fila.getObject("enviada_en", OffsetDateTime.class).toInstant());
    }

    private record FilaCalificacion(
            long id,
            long ofertaId,
            long estudianteId,
            Rol autor,
            String periodo,
            int nota,
            String comentario,
            Instant enviadaEn) {
    }
}
