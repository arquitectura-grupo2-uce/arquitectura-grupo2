package ec.edu.uce.camello.postulaciones;

import java.time.Instant;

import ec.edu.uce.camello.compartido.Afinidad;

public record Postulacion(
        long id,
        long ofertaId,
        long estudianteId,
        EstadoDePostulacion estado,
        Afinidad afinidad,
        Instant enviadaEn) {
}
