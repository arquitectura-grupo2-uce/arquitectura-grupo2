package ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida;

import ec.edu.uce.camello.dominio.ofertas.Turno;

public interface BandejaDeSalida {

    void registrarAceptacion(
            long ofertaId, long estudianteId, long trabajoId, String titulo, Turno turno);

    void registrarDeshacer(long ofertaId, long trabajoId);

    void registrarTerminado(
            long ofertaId, long estudianteId, long trabajoId, String categoria);

    void intentarEntregar();
}
