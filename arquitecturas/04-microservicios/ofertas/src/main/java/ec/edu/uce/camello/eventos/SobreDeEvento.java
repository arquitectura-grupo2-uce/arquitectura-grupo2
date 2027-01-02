package ec.edu.uce.camello.eventos;

import java.time.Instant;

import tools.jackson.databind.JsonNode;

/**
 * Formato común de todos los mensajes de Camello (versión 1).
 * El campo id identifica el evento y es la llave de idempotencia del consumidor.
 */
public record SobreDeEvento(
        String id,
        String tipo,
        int version,
        Instant ocurridoEn,
        JsonNode datos) {
}
