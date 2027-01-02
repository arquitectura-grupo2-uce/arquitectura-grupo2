package ec.edu.uce.camello.dominio.cuentas;

import java.util.List;
import java.util.Map;

/** Lo que las otras partes necesitan del estudiante. El sector es privado: no va en ninguna respuesta. */
public record PerfilDelEstudiante(
        String carrera,
        String sector,
        List<String> habilidades,
        List<ClaseDelEstudiante> clases,
        Map<String, Integer> vecesPorGusto) {
}
