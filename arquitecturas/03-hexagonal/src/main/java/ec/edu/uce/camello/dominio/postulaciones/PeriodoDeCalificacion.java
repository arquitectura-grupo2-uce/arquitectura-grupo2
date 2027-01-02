package ec.edu.uce.camello.dominio.postulaciones;

import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Optional;

import ec.edu.uce.camello.dominio.ofertas.Turno;

/** Dice qué mes se puede calificar ahora. Está vacío si el trabajo todavía no se puede calificar. */
public final class PeriodoDeCalificacion {

    private static final ZoneId HORA_OFICIAL = ZoneId.of("America/Guayaquil");

    private PeriodoDeCalificacion() {
    }

    public static Optional<YearMonth> actual(TrabajoGuardado trabajo, Turno turno, Instant ahora) {
        if (turno.esDeUnSoloDia()) {
            return trabajo.estado() == EstadoDeTrabajo.TERMINADO
                    ? Optional.of(YearMonth.from(turno.fecha()))
                    : Optional.empty();
        }
        return switch (trabajo.estado()) {
            case POR_EMPEZAR -> Optional.empty();
            case EN_CURSO -> Optional.of(mesDe(ahora));
            // Después de terminar no se abren más meses: queda el último que trabajó.
            case TERMINADO -> Optional.of(mesDe(trabajo.terminadoEn()));
        };
    }

    private static YearMonth mesDe(Instant instante) {
        return YearMonth.from(instante.atZone(HORA_OFICIAL));
    }
}
