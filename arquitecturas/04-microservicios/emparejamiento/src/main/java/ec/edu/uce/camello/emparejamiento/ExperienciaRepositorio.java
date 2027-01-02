package ec.edu.uce.camello.emparejamiento;

import java.util.HashMap;
import java.util.Map;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ExperienciaRepositorio {

    private final JdbcTemplate jdbcTemplate;

    public ExperienciaRepositorio(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Map<String, Integer> terminadosPorCategoria(long estudianteId) {
        Map<String, Integer> terminados = new HashMap<>();
        jdbcTemplate.query("""
                SELECT categoria, cantidad
                FROM experiencia
                WHERE estudiante_id = ?
                """, fila -> {
            terminados.put(fila.getString("categoria"), fila.getInt("cantidad"));
        }, estudianteId);
        return terminados;
    }

    public void sumarTerminado(long estudianteId, String categoria) {
        int actualizadas = jdbcTemplate.update("""
                UPDATE experiencia
                SET cantidad = cantidad + 1
                WHERE estudiante_id = ? AND categoria = ?
                """, estudianteId, categoria);
        if (actualizadas > 0) {
            return;
        }
        try {
            jdbcTemplate.update("""
                    INSERT INTO experiencia (estudiante_id, categoria, cantidad)
                    VALUES (?, ?, 1)
                    """, estudianteId, categoria);
        } catch (DuplicateKeyException otroLlegoPrimero) {
            jdbcTemplate.update("""
                    UPDATE experiencia
                    SET cantidad = cantidad + 1
                    WHERE estudiante_id = ? AND categoria = ?
                    """, estudianteId, categoria);
        }
    }
}
