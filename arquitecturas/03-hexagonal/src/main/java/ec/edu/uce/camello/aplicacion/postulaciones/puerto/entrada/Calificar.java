package ec.edu.uce.camello.aplicacion.postulaciones.puerto.entrada;

import java.util.List;

import ec.edu.uce.camello.dominio.cuentas.Rol;
import ec.edu.uce.camello.dominio.postulaciones.Etiqueta;
import ec.edu.uce.camello.dominio.postulaciones.PeriodoCalificado;

public interface Calificar {

    PeriodoCalificado calificar(
            long cuentaId, Rol rol, long trabajoId, int nota, List<Etiqueta> etiquetas, String comentario);
}
