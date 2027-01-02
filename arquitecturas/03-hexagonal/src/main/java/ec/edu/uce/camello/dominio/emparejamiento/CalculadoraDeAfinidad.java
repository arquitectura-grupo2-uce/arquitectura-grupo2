package ec.edu.uce.camello.dominio.emparejamiento;

import java.util.Set;

public class CalculadoraDeAfinidad {

    private static final int MINIMO_POR_HABILIDADES = 12;

    public Afinidad calcular(PerfilParaAfinidad perfil, OfertaParaAfinidad oferta) {
        int terminados = perfil.terminadosPorCategoria().getOrDefault(oferta.categoria(), 0);
        int vecesElegido = perfil.vecesPorGusto().getOrDefault(oferta.gusto(), 0);

        return new Afinidad(
                puntosPorHabilidades(oferta.habilidades(), perfil.habilidades()),
                puntosPorExperiencia(terminados),
                puntosPorCercania(oferta.kmDesdeUce()),
                puntosPorGustos(vecesElegido, oferta.aparicionesDelGusto()));
    }

    public int puntosPorHabilidades(Set<String> pedidas, Set<String> propias) {
        if (pedidas.isEmpty()) {
            return MINIMO_POR_HABILIDADES;
        }
        long cumplidas = pedidas.stream().filter(propias::contains).count();
        long puntos = Math.round(40.0 * cumplidas / pedidas.size());
        return (int) Math.max(MINIMO_POR_HABILIDADES, puntos);
    }

    public int puntosPorExperiencia(int trabajosTerminados) {
        if (trabajosTerminados == 0) {
            return 12;
        }
        return trabajosTerminados == 1 ? 20 : 25;
    }

    public int puntosPorCercania(double kmDesdeUce) {
        return Math.clamp(Math.round(21 - 3 * kmDesdeUce), 6, 20);
    }

    public int puntosPorGustos(int vecesElegido, int apariciones) {
        return (int) Math.round(4 + 11.0 * vecesElegido / apariciones);
    }
}
