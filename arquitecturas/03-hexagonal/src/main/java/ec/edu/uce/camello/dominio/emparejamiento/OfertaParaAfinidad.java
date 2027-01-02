package ec.edu.uce.camello.dominio.emparejamiento;

import java.util.Set;

public record OfertaParaAfinidad(
        Set<String> habilidades,
        String categoria,
        double kmDesdeUce,
        String gusto,
        int aparicionesDelGusto) {
}
