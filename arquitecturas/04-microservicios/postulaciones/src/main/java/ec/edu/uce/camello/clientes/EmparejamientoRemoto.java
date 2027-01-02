package ec.edu.uce.camello.clientes;

import ec.edu.uce.camello.compartido.Evaluacion;

/** Lo que Postulaciones pide a Emparejamiento por HTTP: choque y afinidad de una oferta. */
public interface EmparejamientoRemoto {

    Evaluacion evaluar(long estudianteId, long ofertaId);
}
