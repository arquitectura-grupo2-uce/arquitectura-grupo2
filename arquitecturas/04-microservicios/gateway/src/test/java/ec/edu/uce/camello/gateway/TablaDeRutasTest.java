package ec.edu.uce.camello.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class TablaDeRutasTest {

    /** Las operaciones del contrato, menos `/salud`, que la responde el gateway. */
    @ParameterizedTest
    @CsvSource({
            "/catalogos, CUENTAS",
            "/cuentas, CUENTAS",
            "/codigos, CUENTAS",
            "/sesiones, CUENTAS",
            "/sesiones/renovacion, CUENTAS",
            "/sesiones/actual, CUENTAS",
            "/estudiantes/yo, CUENTAS",
            "/negocios/yo, CUENTAS",
            "/negocios/7, CUENTAS",
            "/ofertas, OFERTAS",
            "/ofertas/mias, OFERTAS",
            "/ofertas/7, OFERTAS",
            "/ofertas/7/foto, OFERTAS",
            "/recomendaciones, EMPAREJAMIENTO",
            "/recomendaciones/7, EMPAREJAMIENTO",
            "/guardados/7, EMPAREJAMIENTO",
            "/postulaciones, POSTULACIONES",
            "/postulaciones/enviadas, POSTULACIONES",
            "/postulaciones/recibidas, POSTULACIONES",
            "/postulaciones/7/estado, POSTULACIONES",
            "/trabajos, POSTULACIONES",
            "/trabajos/7/estado, POSTULACIONES",
            "/trabajos/7/calificaciones, POSTULACIONES",
            "/calificaciones, POSTULACIONES",
    })
    void cadaRutaDelContratoTieneSuServicio(String ruta, Servicio servicio) {
        assertThat(TablaDeRutas.buscar(ruta)).contains(servicio);
    }

    @Test
    void lasFotosVanAlServicioQueLasGuardo() {
        assertThat(TablaDeRutas.buscar("/fotos/ana.png")).contains(Servicio.CUENTAS);
        assertThat(TablaDeRutas.buscar("/fotos/ofertas/local.png")).contains(Servicio.OFERTAS);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/", "//", "/interno/cuentas/1/rol", "/actuator/health", "/otra",
            "/catalogos/../interno/cuentas/1/rol", "/catalogos/%2e%2e/interno/cuentas/1/rol",
            "/catalogos/..;/interno/cuentas/1/rol", "/catalogos//interno", "/fotos/.."
    })
    void loInternoYLoRaroNoSePublica(String ruta) {
        assertThat(TablaDeRutas.buscar(ruta)).isEmpty();
    }
}
