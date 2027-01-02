package ec.edu.uce.camello.cuentas;

import ec.edu.uce.camello.dominio.cuentas.Nota;
import ec.edu.uce.camello.dominio.cuentas.Rol;

/** El perfil tal como lo ve su dueño, incluido el sector privado. */
public record Estudiante(
        long id,
        Rol rol,
        String nombre,
        String correo,
        boolean correoVerificado,
        String fotoUrl,
        EstudianteEditable perfil,
        Nota nota) {
}
