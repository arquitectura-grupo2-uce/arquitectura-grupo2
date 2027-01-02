package ec.edu.uce.camello.dominio.emparejamiento;

import java.text.Normalizer;
import java.util.Collection;
import java.util.Locale;
import java.util.stream.Stream;

import ec.edu.uce.camello.dominio.ofertas.Oferta;

public record FiltroDeRecomendaciones(
        String texto, boolean soloCaben, boolean deMiCarrera, boolean soloGuardadas) {

    public boolean deja(Recomendacion recomendacion, Collection<String> habilidadesDeMiCarrera) {
        Oferta oferta = recomendacion.oferta();
        return contieneElTexto(oferta)
                && (!soloCaben || !recomendacion.choca())
                && (!deMiCarrera || oferta.habilidades().stream().anyMatch(habilidadesDeMiCarrera::contains))
                && (!soloGuardadas || recomendacion.guardada());
    }

    private boolean contieneElTexto(Oferta oferta) {
        if (texto == null || texto.isBlank()) {
            return true;
        }
        String buscado = simplificar(texto.strip());
        return Stream.of(oferta.titulo(), oferta.barrio(), oferta.nombreNegocio())
                .anyMatch(dato -> simplificar(dato).contains(buscado));
    }

    /** Quita tildes y mayúsculas: «Páginas» y «paginas» quedan iguales. */
    private static String simplificar(String dato) {
        return Normalizer.normalize(dato, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
    }
}
