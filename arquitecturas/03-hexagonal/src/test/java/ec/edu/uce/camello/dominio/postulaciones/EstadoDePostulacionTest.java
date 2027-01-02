package ec.edu.uce.camello.dominio.postulaciones;

import static ec.edu.uce.camello.dominio.postulaciones.EstadoDePostulacion.ACEPTADA;
import static ec.edu.uce.camello.dominio.postulaciones.EstadoDePostulacion.ENVIADA;
import static ec.edu.uce.camello.dominio.postulaciones.EstadoDePostulacion.RECHAZADA;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class EstadoDePostulacionTest {

    @Test
    void unaEnviadaSePuedeAceptarORechazar() {
        assertThat(ENVIADA.puedePasarA(ACEPTADA)).isTrue();
        assertThat(ENVIADA.puedePasarA(RECHAZADA)).isTrue();
    }

    @Test
    void unaDecisionSoloSePuedeDeshacer() {
        assertThat(ACEPTADA.puedePasarA(ENVIADA)).isTrue();
        assertThat(RECHAZADA.puedePasarA(ENVIADA)).isTrue();
        assertThat(ACEPTADA.puedePasarA(RECHAZADA)).isFalse();
        assertThat(RECHAZADA.puedePasarA(ACEPTADA)).isFalse();
    }

    @Test
    void quedarseIgualNoEsUnCambio() {
        for (EstadoDePostulacion estado : EstadoDePostulacion.values()) {
            assertThat(estado.puedePasarA(estado)).isFalse();
        }
    }
}
