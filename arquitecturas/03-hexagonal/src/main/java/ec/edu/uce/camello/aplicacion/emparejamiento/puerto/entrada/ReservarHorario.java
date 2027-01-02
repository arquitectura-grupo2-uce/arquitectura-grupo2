package ec.edu.uce.camello.aplicacion.emparejamiento.puerto.entrada;

import ec.edu.uce.camello.dominio.ofertas.Oferta;

public interface ReservarHorario {

    boolean sigueCabiendo(long estudianteId, long ofertaId);

    void ocuparHorario(long estudianteId, long trabajoId, Oferta oferta);

    void liberarHorario(long trabajoId);

    void registrarTrabajoTerminado(long estudianteId, long trabajoId, String categoria);
}
