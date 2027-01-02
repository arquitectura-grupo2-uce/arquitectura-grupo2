package ec.edu.uce.camello.adaptador.salida.persistencia;

import java.util.HashMap;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.ExperienciaRepositorio;

@Repository
public class ExperienciaRepositorioJdbc implements ExperienciaRepositorio {

    private final JdbcTemplate jdbcTemplate;

    public ExperienciaRepositorioJdbc(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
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

    @Override
    public void sumarTerminado(long estudianteId, String categoria) {
        jdbcTemplate.update("""
                INSERT INTO experiencia (estudiante_id, categoria, cantidad)
                VALUES (?, ?, 1)
                ON CONFLICT (estudiante_id, categoria) DO UPDATE SET cantidad = experiencia.cantidad + 1
                """, estudianteId, categoria);
    }
}
