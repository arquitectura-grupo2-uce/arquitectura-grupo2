package ec.edu.uce.camello.eventos;

/**
 * Formato común de todos los mensajes de Camello (versión 1).
 * El campo id identifica el evento y es la llave de idempotencia del consumidor.
 */
public record SobreDeEvento(
        String id,
        String tipo,
        int version,
        String ocurridoEn,
        Object datos) {
}
