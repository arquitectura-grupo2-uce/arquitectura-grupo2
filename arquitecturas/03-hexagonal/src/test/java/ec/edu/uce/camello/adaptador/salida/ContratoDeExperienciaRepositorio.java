package ec.edu.uce.camello.adaptador.salida;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;

import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.ExperienciaRepositorio;

/** Contrato que debe cumplir cualquier adaptador de {@link ExperienciaRepositorio}. */
public interface ContratoDeExperienciaRepositorio {

    ExperienciaRepositorio repositorio();

    @Test
    default void devuelveLosTerminadosDeCadaCategoria() {
        repositorio().sumarTerminado(1L, 101L, "SOPORTE_TECNICO");
        repositorio().sumarTerminado(1L, 102L, "DATOS");
        repositorio().sumarTerminado(1L, 103L, "DATOS");

        assertThat(repositorio().terminadosPorCategoria(1L))
                .isEqualTo(Map.of("SOPORTE_TECNICO", 1, "DATOS", 2));
    }

    @Test
    default void noDuplicaLaExperienciaSiElMismoTrabajoSeSumaDosVecesOEnParalelo() throws Exception {
        repositorio().sumarTerminado(1L, 101L, "SOPORTE_TECNICO");
        repositorio().sumarTerminado(1L, 101L, "SOPORTE_TECNICO");

        ConcurrenciaDeContrato.ejecutarEnParalelo(
                () -> {
                    repositorio().sumarTerminado(1L, 102L, "DATOS");
                    return null;
                },
                () -> {
                    repositorio().sumarTerminado(1L, 102L, "DATOS");
                    return null;
                });

        assertThat(repositorio().terminadosPorCategoria(1L))
                .isEqualTo(Map.of("SOPORTE_TECNICO", 1, "DATOS", 1));
    }

    @Test
    default void noMezclaLaExperienciaDeOtraPersona() {
        repositorio().sumarTerminado(2L, 201L, "AUDIO");
        repositorio().sumarTerminado(2L, 202L, "AUDIO");

        assertThat(repositorio().terminadosPorCategoria(1L)).isEmpty();
    }
}
