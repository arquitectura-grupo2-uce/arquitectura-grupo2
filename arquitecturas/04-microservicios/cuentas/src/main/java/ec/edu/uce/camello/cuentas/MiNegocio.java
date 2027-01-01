package ec.edu.uce.camello.cuentas;

import ec.edu.uce.camello.cuentas.dominio.Rol;

/** Mi negocio, con la dirección privada que solo ve el dueño. */
public record MiNegocio(
        long id,
        Rol rol,
        String nombre,
        String correo,
        boolean correoVerificado,
        Negocio negocio,
        String direccion) {
}
