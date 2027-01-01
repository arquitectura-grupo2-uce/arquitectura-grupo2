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
        assertThat(ReglasDeCodigo.MAX_INTENTOS_FALLIDOS).isEqualTo(5);
    }
}
