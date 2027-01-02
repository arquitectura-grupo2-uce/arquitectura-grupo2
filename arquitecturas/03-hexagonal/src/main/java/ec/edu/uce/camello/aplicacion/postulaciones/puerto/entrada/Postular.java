package ec.edu.uce.camello.aplicacion.postulaciones.puerto.entrada;

import ec.edu.uce.camello.dominio.postulaciones.PostulacionEnviada;

public interface Postular {

    PostulacionEnviada postular(long estudianteId, long ofertaId);
}
