package ec.edu.uce.camello.eventos;

/** Datos para liberar el horario y sumar la experiencia de un trabajo terminado. */
public record DatosTrabajoTerminado(
        long trabajoId,
        long ofertaId,
        long estudianteId,
        String categoria) {
}
