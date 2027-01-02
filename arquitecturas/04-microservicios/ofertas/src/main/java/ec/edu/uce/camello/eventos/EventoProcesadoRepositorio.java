package ec.edu.uce.camello.eventos;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class EventoProcesadoRepositorio {

    private final JdbcTemplate jdbcTemplate;

    public EventoProcesadoRepositorio(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Deja la marca dentro de la misma transacción que el efecto del evento.
     * Si el evento ya estaba, la llave primaria lanza DuplicateKeyException y
     * la transacción completa se revierte sin tocar los datos.
     */
    public void registrar(String eventoId, String tipo) {
        jdbcTemplate.update("""
                INSERT INTO evento_procesado (evento_id, tipo)
                VALUES (?, ?)
                """, eventoId, tipo);
    }
}
