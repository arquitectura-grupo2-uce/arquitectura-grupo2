package ec.edu.uce.camello.adaptador.salida.persistencia;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.CalificacionRepositorio;
import ec.edu.uce.camello.dominio.cuentas.Rol;
import ec.edu.uce.camello.dominio.errores.CodigoDeError;
import ec.edu.uce.camello.dominio.errores.ErrorDeNegocio;
import ec.edu.uce.camello.dominio.postulaciones.CalificacionGuardada;
import ec.edu.uce.camello.dominio.postulaciones.Etiqueta;

@Repository
public class CalificacionRepositorioJdbc implements CalificacionRepositorio {

    private static final String CONSULTA = """
            SELECT p.oferta_id, p.estudiante_id, c.autor, c.periodo, c.nota, c.comentario, c.enviada_en,
                   ARRAY(SELECT e.etiqueta FROM calificacion_etiqueta e
                         WHERE e.calificacion_id = c.id) AS etiquetas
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

    public CalificacionRepositorioJdbc(@Qualifier("jdbcPostulaciones") JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void crear(
            long trabajoId,
            Rol autor,
            String periodo,
            int nota,
            List<Etiqueta> etiquetas,
            String comentario,
            Instant ahora) {
        try {
            long calificacionId = jdbcTemplate.queryForObject("""
                    INSERT INTO calificacion (trabajo_id, autor, periodo, nota, comentario, enviada_en)
                    VALUES (?, ?, ?, ?, ?, ?)
                    RETURNING id
                    """, Long.class, trabajoId, autor.name(), periodo, nota, comentario,
                    ahora.atOffset(ZoneOffset.UTC));
            for (Etiqueta etiqueta : etiquetas) {
                jdbcTemplate.update("""
                        INSERT INTO calificacion_etiqueta (calificacion_id, etiqueta) VALUES (?, ?)
                        """, calificacionId, etiqueta.name());
            }
        } catch (DuplicateKeyException error) {
            throw new ErrorDeNegocio(
                    CodigoDeError.YA_CALIFICASTE, "Ya enviaste tu nota de este periodo.");
        }
    }

    @Override
    public boolean yaCalifico(long trabajoId, Rol autor, String periodo) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject("""
                SELECT EXISTS (
                    SELECT 1 FROM calificacion WHERE trabajo_id = ? AND autor = ? AND periodo = ?
                )
                """, Boolean.class, trabajoId, autor.name(), periodo));
    }

    @Override
    public List<CalificacionGuardada> delTrabajo(long trabajoId) {
        return jdbcTemplate.query(CONSULTA + "WHERE t.id = ? ORDER BY c.periodo DESC",
                this::leerCalificacion, trabajoId);
    }

    @Override
    public List<CalificacionGuardada> visiblesDelEstudiante(long estudianteId) {
        return jdbcTemplate.query(
                CONSULTA + "WHERE p.estudiante_id = ? AND c.autor = 'EMPLEADOR'" + VISIBLES_DEL_MAS_NUEVO,
                this::leerCalificacion, estudianteId);
    }

    @Override
    public List<CalificacionGuardada> visiblesDeLasOfertas(List<Long> ofertaIds) {
        return jdbcTemplate.query(
                CONSULTA + "WHERE p.oferta_id = ANY (?) AND c.autor = 'ESTUDIANTE'" + VISIBLES_DEL_MAS_NUEVO,
                this::leerCalificacion, (Object) ofertaIds.toArray(Long[]::new));
    }

    private CalificacionGuardada leerCalificacion(ResultSet fila, int numero) throws SQLException {
        String[] etiquetas = (String[]) fila.getArray("etiquetas").getArray();
        return new CalificacionGuardada(
                fila.getLong("oferta_id"),
                fila.getLong("estudiante_id"),
                Rol.valueOf(fila.getString("autor")),
                fila.getString("periodo"),
                fila.getInt("nota"),
                Arrays.stream(etiquetas).map(Etiqueta::valueOf).sorted().toList(),
                fila.getString("comentario"),
                fila.getObject("enviada_en", OffsetDateTime.class).toInstant());
    }
}
