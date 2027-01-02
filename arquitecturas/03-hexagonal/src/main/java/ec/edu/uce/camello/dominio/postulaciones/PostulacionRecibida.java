package ec.edu.uce.camello.dominio.postulaciones;

import java.time.Instant;

import ec.edu.uce.camello.dominio.emparejamiento.Afinidad;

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
