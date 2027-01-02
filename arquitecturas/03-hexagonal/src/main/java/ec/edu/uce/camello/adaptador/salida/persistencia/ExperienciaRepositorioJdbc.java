package ec.edu.uce.camello.adaptador.salida.persistencia;

import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;

import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.ExperienciaRepositorio;

@Repository
public class ExperienciaRepositorioJdbc implements ExperienciaRepositorio {

    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transacciones;

    public ExperienciaRepositorioJdbc(
            @Qualifier("jdbcEmparejamiento") JdbcTemplate jdbcTemplate,
            @Qualifier("transaccionEmparejamiento") TransactionTemplate transacciones) {
        this.jdbcTemplate = jdbcTemplate;
        this.transacciones = transacciones;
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
    public void sumarTerminado(long estudianteId, long trabajoId, String categoria) {
        transacciones.executeWithoutResult(estado -> {
            int registrados = jdbcTemplate.update("""
                    INSERT INTO trabajo_contado (trabajo_id)
                    VALUES (?)
                    ON CONFLICT (trabajo_id) DO NOTHING
                    """, trabajoId);
            if (registrados == 0) {
                return;
            }
            jdbcTemplate.update("""
                    INSERT INTO experiencia (estudiante_id, categoria, cantidad)
                    VALUES (?, ?, 1)
                    ON CONFLICT (estudiante_id, categoria)
                    DO UPDATE SET cantidad = experiencia.cantidad + 1
                    """, estudianteId, categoria);
        });
    }
}
