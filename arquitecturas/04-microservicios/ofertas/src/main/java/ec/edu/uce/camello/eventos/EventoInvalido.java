package ec.edu.uce.camello.eventos;

/** El mensaje no se puede interpretar; reintentarlo no serviría. */
public class EventoInvalido extends RuntimeException {

    public EventoInvalido(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }

    public EventoInvalido(String mensaje) {
        super(mensaje);
    }
}
