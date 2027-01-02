package ec.edu.uce.camello.emparejamiento;

import java.util.HashSet;
import java.util.Set;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class GuardadosRepositorio {

    private final JdbcTemplate jdbcTemplate;

    public GuardadosRepositorio(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void guardar(long estudianteId, long ofertaId) {
        try {
            jdbcTemplate.update("""
                    INSERT INTO oferta_guardada (estudiante_id, oferta_id)
                    VALUES (?, ?)
                    """, estudianteId, ofertaId);
        } catch (DuplicateKeyException yaEstaba) {
            // Guardar dos veces la misma oferta deja el mismo resultado.
        }
    }

    public void quitar(long estudianteId, long ofertaId) {
        jdbcTemplate.update("""
                DELETE FROM oferta_guardada
                WHERE estudiante_id = ? AND oferta_id = ?
                """, estudianteId, ofertaId);
    }

    public Set<Long> guardadasPor(long estudianteId) {
        return new HashSet<>(jdbcTemplate.queryForList("""
                SELECT oferta_id
                FROM oferta_guardada
                WHERE estudiante_id = ?
                """, Long.class, estudianteId));
    }
}
