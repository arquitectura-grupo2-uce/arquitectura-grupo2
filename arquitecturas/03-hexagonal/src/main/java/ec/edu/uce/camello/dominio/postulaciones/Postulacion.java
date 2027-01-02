package ec.edu.uce.camello.dominio.postulaciones;

import java.time.Instant;

import ec.edu.uce.camello.dominio.emparejamiento.Afinidad;

public record Postulacion(
        long id,
        long ofertaId,
        long estudianteId,
        EstadoDePostulacion estado,
        Afinidad afinidad,
        Instant enviadaEn) {
}
