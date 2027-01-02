package ec.edu.uce.camello.ofertas;

/** El turno tal como llega en una oferta nueva: las horas y la fecha se validan antes de convertirlas. */
public record TurnoNuevo(String tipo, String dia, String fecha, String desde, String hasta) {
}
