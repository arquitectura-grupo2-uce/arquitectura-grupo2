package ec.edu.uce.camello.clientes;

import ec.edu.uce.camello.cuentas.DatosDelPostulante;
import ec.edu.uce.camello.cuentas.dominio.Rol;

/** Lo que Postulaciones pide a Cuentas por HTTP. Nunca lee la base de Cuentas. */
public interface CuentasRemotas {

    DatosDelPostulante buscarPostulante(long estudianteId);

    String buscarDireccion(long negocioId);

    Rol buscarRol(long cuentaId);
}
