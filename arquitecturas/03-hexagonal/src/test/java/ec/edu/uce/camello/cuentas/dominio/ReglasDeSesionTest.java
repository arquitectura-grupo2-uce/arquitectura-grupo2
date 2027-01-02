package ec.edu.uce.camello.cuentas.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;

/** Reglas puras de vigencia, renovación de uso único y cierre de sesión. */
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
    void renuevaConElTokenVigenteDeLaSesionActiva() {
        ReglasDeSesion.SesionGuardada sesion = sesion(HASH, null, CREADA.plus(Duration.ofDays(30)));

        assertThat(ReglasDeSesion.evaluarRenovacion(sesion, HASH, CREADA))
                .isEqualTo(ReglasDeSesion.ResultadoDeRenovacion.RENOVAR);
        assertThat(ReglasDeSesion.evaluarRenovacion(
                sesion, HASH, CREADA.plus(Duration.ofDays(30)).minusSeconds(1)))
                .isEqualTo(ReglasDeSesion.ResultadoDeRenovacion.RENOVAR);
        assertThat(ReglasDeSesion.sigueActiva(sesion)).isTrue();
    }

    @Test
    void detectaUnTokenDeRenovacionYaGastado() {
        ReglasDeSesion.SesionGuardada sesion = sesion(HASH, null, CREADA.plus(Duration.ofDays(30)));

        assertThat(ReglasDeSesion.evaluarRenovacion(sesion, "hueva-vieja", CREADA))
                .isEqualTo(ReglasDeSesion.ResultadoDeRenovacion.REUTILIZADA);
    }

    @Test
    void elTokenDeRenovacionVenceALosTreintaDias() {
        ReglasDeSesion.SesionGuardada sesion = sesion(HASH, null, CREADA.plus(Duration.ofDays(30)));

        assertThat(ReglasDeSesion.evaluarRenovacion(sesion, HASH, CREADA.plus(Duration.ofDays(30))))
                .isEqualTo(ReglasDeSesion.ResultadoDeRenovacion.VENCIDA);
        assertThat(ReglasDeSesion.evaluarRenovacion(sesion, HASH, CREADA.plus(Duration.ofDays(31))))
                .isEqualTo(ReglasDeSesion.ResultadoDeRenovacion.VENCIDA);
    }

    @Test
    void unaSesionCerradaNoSeRenuevaNiAceptaTokensDeAcceso() {
        ReglasDeSesion.SesionGuardada cerrada = sesion(HASH, CREADA.plusSeconds(5), CREADA.plus(Duration.ofDays(30)));

        assertThat(ReglasDeSesion.evaluarRenovacion(cerrada, HASH, CREADA.plusSeconds(6)))
                .isEqualTo(ReglasDeSesion.ResultadoDeRenovacion.CERRADA);
        assertThat(ReglasDeSesion.sigueActiva(cerrada)).isFalse();
        assertThat(cerrada.estaCerrada()).isTrue();
    }

    @Test
    void alSalirSeAnulaLaRenovacionSinCerrarLaSesion() {
        String marcador = ReglasDeSesion.marcadorDeRevocacion();
        assertThat(marcador).startsWith(ReglasDeSesion.PREFIJO_REVOCADA);
        assertThat(ReglasDeSesion.esRevocada(marcador)).isTrue();
        assertThat(ReglasDeSesion.esRevocada(HASH)).isFalse();
        assertThat(ReglasDeSesion.esRevocada(null)).isFalse();

        ReglasDeSesion.SesionGuardada revocada = sesion(marcador, null, CREADA.plus(Duration.ofDays(30)));
        assertThat(ReglasDeSesion.evaluarRenovacion(revocada, HASH, CREADA))
                .isEqualTo(ReglasDeSesion.ResultadoDeRenovacion.REVOCADA);
        assertThat(ReglasDeSesion.sigueActiva(revocada)).isTrue();
        assertThat(ReglasDeSesion.marcadorDeRevocacion()).isNotEqualTo(marcador);
    }

    private static ReglasDeSesion.SesionGuardada sesion(
            String tokenRenovacionHash, Instant cerradaEn, Instant venceEn) {
        return new ReglasDeSesion.SesionGuardada(1L, 10L, tokenRenovacionHash, CREADA, venceEn, cerradaEn);
    }
}
