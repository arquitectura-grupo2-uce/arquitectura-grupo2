package ec.edu.uce.camello.adaptador.salida;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import ec.edu.uce.camello.cuentas.SesionRepositorio;
import ec.edu.uce.camello.cuentas.dominio.ReglasDeSesion;

/** Contrato que debe cumplir cualquier adaptador de {@link SesionRepositorio}. */
public interface ContratoDeSesionRepositorio {

    Instant AHORA = Instant.parse("2027-01-04T12:00:00Z");

    SesionRepositorio repositorio();

    long crearCuenta();

    @Test
    default void reservaIdsDistintosCreaBuscaYRevocaRenovacion() {
        long cuenta = crearCuenta();
        long id1 = repositorio().reservarId();
        long id2 = repositorio().reservarId();
        assertThat(id2).isNotEqualTo(id1);

        Instant vence = AHORA.plus(Duration.ofDays(30));
        repositorio().crear(id1, cuenta, "hash-inicial", AHORA, vence);

        ReglasDeSesion.SesionGuardada guardada = repositorio().buscarPorId(id1).orElseThrow();
        assertThat(guardada.cuentaId()).isEqualTo(cuenta);
        assertThat(guardada.tokenRenovacionHash()).isEqualTo("hash-inicial");
        assertThat(guardada.estaCerrada()).isFalse();

        repositorio().revocarRenovacion(id1, "revocada:marca");
        assertThat(repositorio().rotarSiValida(
                id1, cuenta, "hash-inicial", "hash-nuevo", AHORA.plusSeconds(60), vence.plusSeconds(60)))
                .contains(ReglasDeSesion.ResultadoDeRenovacion.REVOCADA);
        assertThat(repositorio().buscarPorId(id1).orElseThrow().estaCerrada()).isFalse();
    }

    @Test
    default void rechazaVencidaIdInexistenteYCuentaDistinta() {
        long cuenta = crearCuenta();
        long id = repositorio().reservarId();
        Instant vence = AHORA.plus(Duration.ofMinutes(5));
        repositorio().crear(id, cuenta, "hash-1", AHORA, vence);

        assertThat(repositorio().rotarSiValida(
                999_999_999L, cuenta, "hash-1", "hash-2", AHORA.plusSeconds(10), vence.plusSeconds(10)))
                .isEmpty();
        assertThat(repositorio().rotarSiValida(
                id, cuenta + 1, "hash-1", "hash-2", AHORA.plusSeconds(10), vence.plusSeconds(10)))
                .isEmpty();
        assertThat(repositorio().rotarSiValida(
                id, cuenta, "hash-1", "hash-2", vence, vence.plusSeconds(10)))
                .contains(ReglasDeSesion.ResultadoDeRenovacion.VENCIDA);
    }

    @Test
    default void rotarSimultaneamenteElMismoTokenSoloRenuevaUnaVezYCierraLaSesion() throws Exception {
        long cuenta = crearCuenta();
        long id = repositorio().reservarId();
        Instant vence = AHORA.plus(Duration.ofDays(30));
        repositorio().crear(id, cuenta, "hash-compartido", AHORA, vence);

        List<Optional<ReglasDeSesion.ResultadoDeRenovacion>> resultados =
                ConcurrenciaDeContrato.ejecutarEnParalelo(
                        () -> repositorio().rotarSiValida(
                                id, cuenta, "hash-compartido", "hash-hilo-1",
                                AHORA.plusSeconds(10), vence.plusSeconds(10)),
                        () -> repositorio().rotarSiValida(
                                id, cuenta, "hash-compartido", "hash-hilo-2",
                                AHORA.plusSeconds(10), vence.plusSeconds(10)));

        List<ReglasDeSesion.ResultadoDeRenovacion> estados = resultados.stream()
                .map(Optional::orElseThrow)
                .toList();
        assertThat(estados).containsExactlyInAnyOrder(
                ReglasDeSesion.ResultadoDeRenovacion.RENOVAR,
                ReglasDeSesion.ResultadoDeRenovacion.REUTILIZADA);

        // La detección de reutilización cierra la sesión incluso si quien llamó luego lanza un error.
        ReglasDeSesion.SesionGuardada finalSesion = repositorio().buscarPorId(id).orElseThrow();
        assertThat(finalSesion.estaCerrada()).isTrue();
        assertThat(repositorio().rotarSiValida(
                id, cuenta, "hash-hilo-1", "hash-otro", AHORA.plusSeconds(20), vence.plusSeconds(20)))
                .contains(ReglasDeSesion.ResultadoDeRenovacion.CERRADA);
    }
}
