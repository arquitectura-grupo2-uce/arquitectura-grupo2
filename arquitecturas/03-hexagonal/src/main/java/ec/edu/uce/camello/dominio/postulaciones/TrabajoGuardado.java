package ec.edu.uce.camello.dominio.postulaciones;

import java.time.Instant;

public record TrabajoGuardado(
        long id,
        long ofertaId,
        long estudianteId,
        EstadoDeTrabajo estado,
        Instant terminadoEn) {
}
