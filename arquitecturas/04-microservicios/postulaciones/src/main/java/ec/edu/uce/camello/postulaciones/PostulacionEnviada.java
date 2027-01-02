package ec.edu.uce.camello.postulaciones;

import java.time.Instant;

import ec.edu.uce.camello.compartido.Afinidad;
import ec.edu.uce.camello.ofertas.Oferta;

public record PostulacionEnviada(
        long id,
        long ofertaId,
        EstadoDePostulacion estado,
        Afinidad afinidad,
        Instant enviadaEn,
        Oferta oferta) {

    public static PostulacionEnviada crear(Postulacion postulacion, Oferta oferta) {
        return new PostulacionEnviada(
                postulacion.id(), postulacion.ofertaId(), postulacion.estado(),
                postulacion.afinidad(), postulacion.enviadaEn(), oferta);
    }
}
