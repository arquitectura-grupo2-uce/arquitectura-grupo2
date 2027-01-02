package ec.edu.uce.camello.dominio.emparejamiento;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

class UbicacionTest {

    private final Ubicacion centro = new Ubicacion(0, -78.5);

    @Test
    void unGradoDeLatitudMideUnosCientoOnceKilometros() {
        assertThat(centro.kmHasta(new Ubicacion(1, -78.5))).isCloseTo(111.19, within(0.01));
    }

    @Test
    void elMismoLugarEstaACero() {
        assertThat(centro.kmHasta(centro)).isZero();
    }

    @Test
    void estaCercaHastaLosDosKilometrosSinRedondear() {
        Ubicacion justoAntes = new Ubicacion(1.99 / 111.195, -78.5);
        Ubicacion justoDespues = new Ubicacion(2.01 / 111.195, -78.5);

        assertThat(centro.estaCercaDe(justoAntes)).isTrue();
        assertThat(centro.estaCercaDe(justoDespues)).isFalse();
    }
}
