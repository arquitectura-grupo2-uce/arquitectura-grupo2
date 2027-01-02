package ec.edu.uce.camello.postulaciones;

import java.time.Instant;

import ec.edu.uce.camello.compartido.Afinidad;

public record PostulacionRecibida(
        long id,
        long ofertaId,
        EstadoDePostulacion estado,
        Afinidad afinidad,
        Instant enviadaEn,
        Postulante postulante) {

    public static PostulacionRecibida crear(Postulacion postulacion, Postulante postulante) {
        return new PostulacionRecibida(
                postulacion.id(), postulacion.ofertaId(), postulacion.estado(),
                postulacion.afinidad(), postulacion.enviadaEn(), postulante);
    }
}
