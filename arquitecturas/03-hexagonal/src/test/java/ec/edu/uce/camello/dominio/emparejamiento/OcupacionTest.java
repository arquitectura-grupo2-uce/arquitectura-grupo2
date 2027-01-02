package ec.edu.uce.camello.dominio.emparejamiento;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.DayOfWeek;
import java.time.LocalTime;

import org.junit.jupiter.api.Test;

class OcupacionTest {

    private final Bloque bloque = new Bloque(
            DayOfWeek.MONDAY, LocalTime.of(10, 0), LocalTime.of(12, 0));

    @Test
    void conservaElNombreDeLaMateria() {
        assertThat(clase("Programación Web").nombre()).isEqualTo("Programación Web");
    }

    @Test
    void diceTuClaseSiNoTieneMateria() {
        assertThat(clase(null).nombre()).isEqualTo("tu clase");
        assertThat(clase("  ").nombre()).isEqualTo("tu clase");
    }

    private Ocupacion clase(String materia) {
        return new Ocupacion(TipoDeOcupacion.CLASE, materia, bloque);
    }
}
