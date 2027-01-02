package ec.edu.uce.camello.aplicacion.postulaciones.puerto.entrada;

import java.util.List;

import ec.edu.uce.camello.dominio.postulaciones.EstadoDePostulacion;
import ec.edu.uce.camello.dominio.postulaciones.PostulacionEnviada;
import ec.edu.uce.camello.dominio.postulaciones.PostulacionRecibida;

public interface ConsultarPostulaciones {

    List<PostulacionEnviada> listarEnviadas(long estudianteId, EstadoDePostulacion estado);

    List<PostulacionRecibida> listarRecibidas(long empleadorId, long ofertaId);
}
