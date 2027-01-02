package ec.edu.uce.camello.cuentas;

import ec.edu.uce.camello.dominio.cuentas.Rol;

public record Cuenta(long id, Rol rol, String nombre, String correo, boolean correoVerificado) {
}
