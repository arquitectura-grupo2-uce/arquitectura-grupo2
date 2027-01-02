package ec.edu.uce.camello.dominio.emparejamiento;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.Test;

class SemanaTest {

    private final Ocupacion clase = new Ocupacion(
            TipoDeOcupacion.CLASE, "Programación Web", lunes(10, 12));
    private final Ocupacion trabajo = new Ocupacion(
            TipoDeOcupacion.TRABAJO, "Soporte técnico", lunes(8, 10));

    private final Semana semana = new Semana(List.of(clase, trabajo));

    @Test
    void estaLibreSiNadaSeCruza() {
        assertThat(semana.primerChoqueCon(lunes(14, 16))).isEmpty();
    }

    @Test
    void encuentraLaClaseQueChoca() {
        assertThat(semana.primerChoqueCon(lunes(11, 13))).contains(clase);
    }

    @Test
    void encuentraElTrabajoQueChoca() {
        assertThat(semana.primerChoqueCon(lunes(7, 9))).contains(trabajo);
    }

    @Test
    void siHayVariosDevuelveElQueEmpiezaPrimero() {
        assertThat(semana.primerChoqueCon(lunes(9, 11))).contains(trabajo);
    }

    private static Bloque lunes(int desde, int hasta) {
        return new Bloque(DayOfWeek.MONDAY, LocalTime.of(desde, 0), LocalTime.of(hasta, 0));
    }
}
