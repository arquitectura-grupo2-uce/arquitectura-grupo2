package ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida;

import ec.edu.uce.camello.dominio.cuentas.DatosDelPostulante;
import ec.edu.uce.camello.dominio.cuentas.Rol;

public interface ConsultaDeParticipantes {

    DatosDelPostulante buscarPostulante(long estudianteId);

    String buscarDireccion(long negocioId);

    Rol buscarRol(long cuentaId);
}
