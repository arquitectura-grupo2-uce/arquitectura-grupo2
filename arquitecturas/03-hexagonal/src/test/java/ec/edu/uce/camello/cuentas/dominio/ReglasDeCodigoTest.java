package ec.edu.uce.camello.cuentas.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.Random;
import java.util.random.RandomGenerator;

import org.junit.jupiter.api.Test;

/** Reglas puras de los códigos de 4 números que llegan al correo. */
class ReglasDeCodigoTest {

    private static final Instant CREADO = Instant.parse("2026-01-15T12:00:00Z");
    private static final String HASH = "huella-del-codigo";

    @Test
    void generaSiempreCuatroNumeros() {
        RandomGenerator azar = new Random(2026);
        for (int intento = 0; intento < 200; intento++) {
            String codigo = ReglasDeCodigo.generar(azar);
            assertThat(codigo).matches("\\d{4}").hasSize(4);
            assertThat(ReglasDeCodigo.tieneFormatoValido(codigo)).isTrue();
        }
    }

    @Test
    void reconoceSoloCuatroDigitos() {
        assertThat(ReglasDeCodigo.tieneFormatoValido("0000")).isTrue();
        assertThat(ReglasDeCodigo.tieneFormatoValido("1234")).isTrue();
        for (String invalido : new String[] {null, "", "123", "12345", "12a4", " 1234", "١٢٣٤"}) {
            assertThat(ReglasDeCodigo.tieneFormatoValido(invalido)).as("código %s", invalido).isFalse();
        }
    }

    @Test
    void venceDiezMinutosDespuesDeCrearse() {
        assertThat(ReglasDeCodigo.VIGENCIA).isEqualTo(Duration.ofMinutes(10));
        assertThat(ReglasDeCodigo.venceDesde(CREADO)).isEqualTo(CREADO.plus(Duration.ofMinutes(10)));
    }

    @Test
    void sirveMientrasNoSeUseNiVenZcaYLaHuellaCoincida() {
        ReglasDeCodigo.CodigoGuardado codigo = codigo(0, null, CREADO.plus(Duration.ofMinutes(10)));

        assertThat(ReglasDeCodigo.evaluar(codigo, HASH, CREADO)).isEqualTo(ReglasDeCodigo.EstadoDeCodigo.SIRVE);
        assertThat(ReglasDeCodigo.evaluar(
                codigo, HASH, CREADO.plus(Duration.ofMinutes(10)).minusSeconds(1)))
                .isEqualTo(ReglasDeCodigo.EstadoDeCodigo.SIRVE);
        assertThat(ReglasDeCodigo.evaluar(codigo, "otra-huella", CREADO))
                .isEqualTo(ReglasDeCodigo.EstadoDeCodigo.INCORRECTO);
    }

    @Test
    void unCodigoVencidoYaNoSirveAunqueSeaCorrecto() {
        ReglasDeCodigo.CodigoGuardado codigo = codigo(0, null, CREADO.plus(Duration.ofMinutes(10)));

        assertThat(ReglasDeCodigo.evaluar(codigo, HASH, CREADO.plus(Duration.ofMinutes(10))))
                .isEqualTo(ReglasDeCodigo.EstadoDeCodigo.VENCIDO);
        assertThat(ReglasDeCodigo.evaluar(codigo, HASH, CREADO.plus(Duration.ofMinutes(11))))
                .isEqualTo(ReglasDeCodigo.EstadoDeCodigo.VENCIDO);
    }

    @Test
    void unCodigoUsadoYaNoSirveAunqueSeaCorrecto() {
        ReglasDeCodigo.CodigoGuardado codigo = codigo(0, CREADO.plusSeconds(5), CREADO.plus(Duration.ofMinutes(10)));

        assertThat(ReglasDeCodigo.evaluar(codigo, HASH, CREADO.plusSeconds(6)))
                .isEqualTo(ReglasDeCodigo.EstadoDeCodigo.USADO);
    }

    @Test
    void seAnulaAlLlegarACincoIntentosFallidos() {
        assertThat(ReglasDeCodigo.MAX_INTENTOS_FALLIDOS).isEqualTo(5);

        ReglasDeCodigo.CodigoGuardado conCuatro = codigo(4, null, CREADO.plus(Duration.ofMinutes(10)));
        assertThat(ReglasDeCodigo.evaluar(conCuatro, "otra", CREADO))
                .isEqualTo(ReglasDeCodigo.EstadoDeCodigo.INCORRECTO);

        ReglasDeCodigo.CodigoGuardado agotado = codigo(5, null, CREADO.plus(Duration.ofMinutes(10)));
        assertThat(ReglasDeCodigo.evaluar(agotado, HASH, CREADO))
                .isEqualTo(ReglasDeCodigo.EstadoDeCodigo.ANULADO);
    }

    private static ReglasDeCodigo.CodigoGuardado codigo(
            int intentosFallidos, Instant usadoEn, Instant venceEn) {
        return new ReglasDeCodigo.CodigoGuardado(
                1L, 10L, HASH, CREADO, venceEn, intentosFallidos, usadoEn);
    }
}
