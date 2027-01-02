package ec.edu.uce.camello.eventos;

/** Datos para liberar el horario cuando se deshace una aceptación. */
public record DatosEleccionDeshecha(
        long postulacionId,
        long ofertaId,
        long estudianteId,
        long trabajoId) {
}
