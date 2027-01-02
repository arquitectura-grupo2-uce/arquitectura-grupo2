package ec.edu.uce.camello.aplicacion.postulaciones.puerto.entrada;

import java.util.List;

import ec.edu.uce.camello.dominio.cuentas.Rol;
import ec.edu.uce.camello.dominio.postulaciones.EstadoDeTrabajo;
import ec.edu.uce.camello.dominio.postulaciones.Trabajo;

public interface GestionarTrabajos {

    List<Trabajo> listarTrabajos(long cuentaId, Rol rol, EstadoDeTrabajo estado);

    Trabajo avanzarTrabajo(long cuentaId, Rol rol, long trabajoId, EstadoDeTrabajo siguiente);
}
