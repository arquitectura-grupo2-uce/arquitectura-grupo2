package ec.edu.uce.camello.cuentas.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;

/** Reglas puras de vigencia, activación y revocación de sesión. */
class ReglasDeSesionTest {

    private static final Instant CREADA = Instant.parse("2026-01-15T12:00:00Z");
    private static final String HASH = "huella-de-renovacion";

    @Test
    void elTokenDeAccesoDuraUnaHoraYElDeRenovacionTreintaDias() {
        assertThat(ReglasDeSesion.VIGENCIA_TOKEN).isEqualTo(Duration.ofHours(1));
        assertThat(ReglasDeSesion.VIGENCIA_RENOVACION).isEqualTo(Duration.ofDays(30));
        assertThat(ReglasDeSesion.venceTokenDesde(CREADA)).isEqualTo(CREADA.plus(Duration.ofHours(1)));
        assertThat(ReglasDeSesion.venceRenovacionDesde(CREADA)).isEqualTo(CREADA.plus(Duration.ofDays(30)));
    }

    @Test
    void unaSesionAbiertaEstaActivaYUnaCerradaNoAceptaTokensDeAcceso() {
        ReglasDeSesion.SesionGuardada abierta = sesion(HASH, null, CREADA.plus(Duration.ofDays(30)));
        assertThat(ReglasDeSesion.sigueActiva(abierta)).isTrue();
        assertThat(abierta.estaCerrada()).isFalse();

        ReglasDeSesion.SesionGuardada cerrada = sesion(HASH, CREADA.plusSeconds(5), CREADA.plus(Duration.ofDays(30)));
        assertThat(ReglasDeSesion.sigueActiva(cerrada)).isFalse();
        assertThat(cerrada.estaCerrada()).isTrue();
    }

    @Test
    void alSalirGeneraMarcadorUnicoDeRevocacion() {
        String marcador = ReglasDeSesion.marcadorDeRevocacion();
        assertThat(marcador).startsWith(ReglasDeSesion.PREFIJO_REVOCADA);
        assertThat(ReglasDeSesion.marcadorDeRevocacion()).isNotEqualTo(marcador);

        ReglasDeSesion.SesionGuardada revocada = sesion(marcador, null, CREADA.plus(Duration.ofDays(30)));
        assertThat(ReglasDeSesion.sigueActiva(revocada)).isTrue();
    }

    private static ReglasDeSesion.SesionGuardada sesion(
            String tokenRenovacionHash, Instant cerradaEn, Instant venceEn) {
        return new ReglasDeSesion.SesionGuardada(1L, 10L, tokenRenovacionHash, CREADA, venceEn, cerradaEn);
    }
}
