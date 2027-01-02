package ec.edu.uce.camello.dominio.emparejamiento;

import java.util.Map;
import java.util.Set;

public record PerfilParaAfinidad(
        Set<String> habilidades,
        Map<String, Integer> terminadosPorCategoria,
        Map<String, Integer> vecesPorGusto) {
}
