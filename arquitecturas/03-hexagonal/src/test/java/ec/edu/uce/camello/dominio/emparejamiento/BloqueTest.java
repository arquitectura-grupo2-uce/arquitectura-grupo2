package ec.edu.uce.camello.dominio.emparejamiento;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.DayOfWeek;
import java.time.LocalTime;

import org.junit.jupiter.api.Test;

class BloqueTest {

    private final Bloque clase = crearBloque(DayOfWeek.MONDAY, "10:00", "12:00");

    @Test
    void chocaSiCompartenUnaHora() {
        assertTrue(clase.chocaCon(crearBloque(DayOfWeek.MONDAY, "11:00", "13:00")));
    }

    @Test
    void chocaSiUnoEstaDentroDelOtro() {
        assertTrue(clase.chocaCon(crearBloque(DayOfWeek.MONDAY, "09:00", "13:00")));
    }

    @Test
    void noChocaSiSoloSeTocanEnElBorde() {
        assertFalse(clase.chocaCon(crearBloque(DayOfWeek.MONDAY, "12:00", "14:00")));
        assertFalse(clase.chocaCon(crearBloque(DayOfWeek.MONDAY, "08:00", "10:00")));
    }

    @Test
    void noChocaSiEsOtroDia() {
        assertFalse(clase.chocaCon(crearBloque(DayOfWeek.TUESDAY, "10:00", "12:00")));
    }

    @Test
    void noAceptaTerminarAntesDeEmpezar() {
        assertThrows(IllegalArgumentException.class,
                () -> crearBloque(DayOfWeek.MONDAY, "12:00", "10:00"));
    }

    private static Bloque crearBloque(DayOfWeek dia, String desde, String hasta) {
        return new Bloque(dia, LocalTime.parse(desde), LocalTime.parse(hasta));
    }
}
