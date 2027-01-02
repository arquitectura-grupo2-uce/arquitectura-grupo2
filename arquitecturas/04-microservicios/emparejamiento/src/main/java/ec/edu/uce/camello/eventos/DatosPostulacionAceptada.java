package ec.edu.uce.camello.eventos;

import ec.edu.uce.camello.ofertas.Turno;

/** Datos que Emparejamiento necesita para ocupar el horario sin consultar a Ofertas. */
public record DatosPostulacionAceptada(
        long postulacionId,
        long ofertaId,
        long estudianteId,
        long trabajoId,
        String tituloOferta,
        Turno turno,
        String categoria) {
}
