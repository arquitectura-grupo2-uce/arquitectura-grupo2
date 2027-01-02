package ec.edu.uce.camello.cuentas.seguridad;

import ec.edu.uce.camello.dominio.cuentas.Rol;

/** Datos de la sesión validada que acompaña a una petición autenticada. */
public record SesionAutenticada(long cuentaId, long sesionId, Rol rol) {
}
