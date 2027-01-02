package ec.edu.uce.camello.aplicacion.postulaciones.puerto.entrada;

import ec.edu.uce.camello.dominio.postulaciones.EstadoDePostulacion;
import ec.edu.uce.camello.dominio.postulaciones.PostulacionRecibida;

public interface DecidirPostulacion {

    PostulacionRecibida decidir(long empleadorId, long postulacionId, EstadoDePostulacion decision);
}
