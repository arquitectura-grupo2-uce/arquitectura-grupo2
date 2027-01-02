package ec.edu.uce.camello.dominio.postulaciones;

import static ec.edu.uce.camello.dominio.postulaciones.EstadoDeTrabajo.EN_CURSO;
import static ec.edu.uce.camello.dominio.postulaciones.EstadoDeTrabajo.POR_EMPEZAR;
import static ec.edu.uce.camello.dominio.postulaciones.EstadoDeTrabajo.TERMINADO;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;

import org.junit.jupiter.api.Test;

import ec.edu.uce.camello.dominio.ofertas.Turno;

class ReglasDeTrabajoTest {

    private static final Instant ENERO = Instant.parse("2027-01-15T15:00:00Z");
    private static final Turno SEMANAL = new Turno(
            "SEMANAL", "LUNES", null, LocalTime.of(9, 0), LocalTime.of(11, 0));
    private static final Turno UNICO = new Turno(
            "UNICO", null, LocalDate.of(2026, 12, 30), LocalTime.of(9, 0), LocalTime.of(11, 0));

    @Test
    void unoSemanalEmpiezaYDespuesTermina() {
        assertThat(POR_EMPEZAR.puedePasarA(EN_CURSO, false)).isTrue();
        assertThat(EN_CURSO.puedePasarA(TERMINADO, false)).isTrue();
        assertThat(POR_EMPEZAR.puedePasarA(TERMINADO, false)).isFalse();
    }

    @Test
    void unoDeUnSoloDiaTerminaDirecto() {
        assertThat(POR_EMPEZAR.puedePasarA(TERMINADO, true)).isTrue();
        assertThat(POR_EMPEZAR.puedePasarA(EN_CURSO, true)).isFalse();
    }

    @Test
    void unoTerminadoNoSeReabre() {
        for (EstadoDeTrabajo siguiente : EstadoDeTrabajo.values()) {
            assertThat(TERMINADO.puedePasarA(siguiente, false)).isFalse();
            assertThat(TERMINADO.puedePasarA(siguiente, true)).isFalse();
        }
    }

    @Test
    void elSemanalSeCalificaPorMesDesdeQueEmpieza() {
        assertThat(PeriodoDeCalificacion.actual(trabajo(POR_EMPEZAR, null), SEMANAL, ENERO)).isEmpty();
        assertThat(PeriodoDeCalificacion.actual(trabajo(EN_CURSO, null), SEMANAL, ENERO))
                .contains(YearMonth.of(2027, 1));
    }

    @Test
    void despuesDeTerminarQuedaElUltimoMesTrabajado() {
        TrabajoGuardado terminado = trabajo(TERMINADO, Instant.parse("2026-12-20T15:00:00Z"));

        assertThat(PeriodoDeCalificacion.actual(terminado, SEMANAL, ENERO)).contains(YearMonth.of(2026, 12));
    }

    @Test
    void elDeUnSoloDiaSeCalificaAlTerminarEnElMesQueSeHizo() {
        assertThat(PeriodoDeCalificacion.actual(trabajo(POR_EMPEZAR, null), UNICO, ENERO)).isEmpty();
        assertThat(PeriodoDeCalificacion.actual(trabajo(TERMINADO, ENERO), UNICO, ENERO))
                .contains(YearMonth.of(2026, 12));
    }

    @Test
    void elMesCambiaConLaHoraDeEcuador() {
        Instant ultimaNocheDeDiciembre = Instant.parse("2027-01-01T03:00:00Z");

        assertThat(PeriodoDeCalificacion.actual(trabajo(EN_CURSO, null), SEMANAL, ultimaNocheDeDiciembre))
                .contains(YearMonth.of(2026, 12));
    }

    private static TrabajoGuardado trabajo(EstadoDeTrabajo estado, Instant terminadoEn) {
        return new TrabajoGuardado(1, 1, 1, estado, terminadoEn);
    }
}
