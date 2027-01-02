package ec.edu.uce.camello.eventos;

/** Envío de un mensaje al intercambio de eventos. Lanza excepción si no se pudo confirmar. */
public interface Mensajeria {

    void publicar(String exchange, String routingKey, String cuerpo);
}
