package ec.edu.uce.camello.eventos;

/** Un evento guardado en la bandeja de salida que todavía no se confirma en RabbitMQ. */
public record EventoPendiente(
        String id,
        String tipo,
        String routingKey,
        String cuerpo,
        int intentos) {
}
