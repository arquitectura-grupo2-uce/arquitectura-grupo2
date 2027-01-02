package ec.edu.uce.camello.cuentas;

import java.util.List;

/** Datos que el estudiante puede editar de su perfil. */
public record EstudianteEditable(
        String carrera,
        Integer semestre,
        String fechaNacimiento,
        List<String> habilidades,
        String sector,
        List<Clase> clases,
        List<String> elecciones) {
}
