package ec.edu.uce.camello.eventos;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class OutboxRepositorio {

    private final JdbcTemplate jdbcTemplate;

    public OutboxRepositorio(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** Se llama dentro de la misma transacción que el cambio de estado. */
    public void guardar(String id, String tipo, String routingKey, String cuerpo, Instant creadoEn) {
        jdbcTemplate.update("""
                INSERT INTO evento_saliente (id, tipo, routing_key, cuerpo, creado_en)
                VALUES (?, ?, ?, ?, ?)
                """, id, tipo, routingKey, cuerpo, creadoEn.atOffset(ZoneOffset.UTC));
    }

    public List<EventoPendiente> pendientes(int limite) {
        return jdbcTemplate.query("""
                SELECT id, tipo, routing_key, cuerpo, intentos
                FROM evento_saliente
                WHERE enviado_en IS NULL
                ORDER BY creado_en, id
                LIMIT ?
                """, (fila, numero) -> new EventoPendiente(
                fila.getString("id"),
                fila.getString("tipo"),
                fila.getString("routing_key"),
                fila.getString("cuerpo"),
                fila.getInt("intentos")), limite);
    }

    public void marcarEnviado(String id, Instant enviadoEn) {
        jdbcTemplate.update("""
                UPDATE evento_saliente
                SET enviado_en = ?, intentos = intentos + 1, ultimo_error = NULL
                WHERE id = ?
                """, OffsetDateTime.ofInstant(enviadoEn, ZoneOffset.UTC), id);
    }

    public void registrarFallo(String id, String error) {
        String recortado = error == null ? "Error desconocido"
                : error.length() > 380 ? error.substring(0, 380) : error;
        jdbcTemplate.update("""
                UPDATE evento_saliente
                SET intentos = intentos + 1, ultimo_error = ?
                WHERE id = ?
                """, recortado, id);
    }
}
