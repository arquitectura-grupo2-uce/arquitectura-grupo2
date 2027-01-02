package ec.edu.uce.camello.aplicacion.postulaciones.puerto.entrada;

import java.util.List;

import ec.edu.uce.camello.dominio.cuentas.Nota;
import ec.edu.uce.camello.dominio.cuentas.NotaDelNegocio;
import ec.edu.uce.camello.dominio.cuentas.Rol;
import ec.edu.uce.camello.dominio.postulaciones.Calificacion;
import ec.edu.uce.camello.dominio.postulaciones.PeriodoCalificado;

public interface ConsultarNotas {

    List<PeriodoCalificado> verCalificacionesDelTrabajo(long cuentaId, Rol rol, long trabajoId);

    List<Calificacion> listarRecibidas(long cuentaId);

    Nota notaDelEstudiante(long estudianteId);

    NotaDelNegocio notaDelNegocio(long negocioId);

    int estudiantesQueTrabajaron(long negocioId);
}
