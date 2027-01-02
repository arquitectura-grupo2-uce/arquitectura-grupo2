package ec.edu.uce.camello.adaptador.salida;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import ec.edu.uce.camello.cuentas.CodigoRepositorio;
import ec.edu.uce.camello.cuentas.dominio.ReglasDeCodigo;

/** Contrato que debe cumplir cualquier adaptador de {@link CodigoRepositorio}. */
public interface ContratoDeCodigoRepositorio {

    Instant AHORA = Instant.parse("2027-01-04T12:00:00Z");

    CodigoRepositorio repositorio();

    long crearCuenta();

    @Test
    default void evaluaCicloCompletoDeCodigoVigenciaIntentosEInvalidacion() {
        long cuenta = crearCuenta();
        assertThat(repositorio().consumirSiSirve(cuenta, "hash-1", AHORA)).isEmpty();

        Instant vence = AHORA.plus(Duration.ofMinutes(10));
        repositorio().insertar(cuenta, "hash-1", AHORA, vence);

        // Cinco intentos fallidos quedan persistidos y bloquean el sexto aunque sea correcto.
        for (int i = 0; i < ReglasDeCodigo.MAX_INTENTOS_FALLIDOS; i++) {
            assertThat(repositorio().consumirSiSirve(cuenta, "incorrecto", AHORA.plusSeconds(i + 1)))
                    .contains(ReglasDeCodigo.EstadoDeCodigo.INCORRECTO);
        }
        assertThat(repositorio().consumirSiSirve(cuenta, "hash-1", AHORA.plusSeconds(10)))
                .contains(ReglasDeCodigo.EstadoDeCodigo.ANULADO);

        // Un código vencido devuelve VENCIDO y invalidarVigentes lo marca usado.
        repositorio().invalidarVigentes(cuenta, AHORA.plusSeconds(20));
        repositorio().insertar(cuenta, "hash-2", AHORA.plusSeconds(20), AHORA.plus(Duration.ofMinutes(5)));
        assertThat(repositorio().consumirSiSirve(cuenta, "hash-2", AHORA.plus(Duration.ofMinutes(5))))
                .contains(ReglasDeCodigo.EstadoDeCodigo.VENCIDO);

        repositorio().invalidarVigentes(cuenta, AHORA.plus(Duration.ofMinutes(6)));
        assertThat(repositorio().consumirSiSirve(cuenta, "hash-2", AHORA.plus(Duration.ofMinutes(6))))
                .contains(ReglasDeCodigo.EstadoDeCodigo.USADO);
    }

    @Test
    default void consumirSimultaneamenteElMismoCodigoSoloSirveUnaVez() throws Exception {
        long cuenta = crearCuenta();
        repositorio().insertar(cuenta, "hash-unico", AHORA, AHORA.plus(Duration.ofMinutes(10)));

        List<Optional<ReglasDeCodigo.EstadoDeCodigo>> resultados =
                ConcurrenciaDeContrato.ejecutarEnParalelo(
                        () -> repositorio().consumirSiSirve(cuenta, "hash-unico", AHORA.plusSeconds(1)),
                        () -> repositorio().consumirSiSirve(cuenta, "hash-unico", AHORA.plusSeconds(1)));

        List<ReglasDeCodigo.EstadoDeCodigo> estados = resultados.stream()
                .map(Optional::orElseThrow)
                .toList();
        assertThat(estados).containsExactlyInAnyOrder(
                ReglasDeCodigo.EstadoDeCodigo.SIRVE,
                ReglasDeCodigo.EstadoDeCodigo.USADO);
    }
}
