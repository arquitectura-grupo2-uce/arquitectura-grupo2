package ec.edu.uce.camello.dominio.cuentas;

import java.util.List;

/** Lo único del estudiante que puede ver un empleador. */
public record DatosDelPostulante(
        long id,
        String nombre,
        String carrera,
        int semestre,
        String fotoUrl,
        List<String> habilidades) {
}
