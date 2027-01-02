package ec.edu.uce.camello.dominio.emparejamiento;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;

import org.junit.jupiter.api.Test;

class BloqueUnicoTest {

    private static final LocalDate LUNES_11 = LocalDate.of(2027, 1, 11);
    private static final LocalDate LUNES_18 = LocalDate.of(2027, 1, 18);

    private final Bloque claseDelLunes = new Bloque(
            DayOfWeek.MONDAY, LocalTime.of(10, 0), LocalTime.of(12, 0));

    @Test
    void chocaConLaClaseDeEseDiaDeLaSemana() {
        assertThat(unico(LUNES_11).chocaCon(claseDelLunes)).isTrue();
        assertThat(claseDelLunes.chocaCon(unico(LUNES_11))).isTrue();
    }

    @Test
    void noChocaConLaClaseSiCaeOtroDia() {
        assertThat(unico(LUNES_11.plusDays(1)).chocaCon(claseDelLunes)).isFalse();
    }

    @Test
    void dosUnicosChocanSiSonLaMismaFecha() {
        assertThat(unico(LUNES_11).chocaCon(unico(LUNES_11))).isTrue();
    }

    @Test
    void dosUnicosNoChocanSiSonLunesDistintos() {
        assertThat(unico(LUNES_11).chocaCon(unico(LUNES_18))).isFalse();
    }

    private static Bloque unico(LocalDate fecha) {
        return new Bloque(fecha, LocalTime.of(11, 0), LocalTime.of(13, 0));
    }
}
