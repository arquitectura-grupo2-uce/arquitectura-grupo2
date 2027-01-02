package ec.edu.uce.camello.dominio.emparejamiento;

import java.util.Comparator;

import ec.edu.uce.camello.dominio.ofertas.Oferta;

public record Recomendacion(
        Oferta oferta,
        Choque choque,
        Afinidad afinidad,
        boolean cercaDeTuCasa,
        boolean guardada) {

    /** Primero las que caben, luego por afinidad de mayor a menor y, si empatan, por id. */
    public static final Comparator<Recomendacion> ORDEN = Comparator
            .comparing(Recomendacion::choca)
            .thenComparing(recomendacion -> recomendacion.afinidad().total(), Comparator.reverseOrder())
            .thenComparing(recomendacion -> recomendacion.oferta().id());

    public boolean choca() {
        return choque != null;
    }
}
