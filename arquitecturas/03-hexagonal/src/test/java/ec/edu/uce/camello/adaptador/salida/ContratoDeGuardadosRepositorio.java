package ec.edu.uce.camello.adaptador.salida;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.GuardadosRepositorio;

/** Contrato que debe cumplir cualquier adaptador de {@link GuardadosRepositorio}. */
public interface ContratoDeGuardadosRepositorio {

    GuardadosRepositorio repositorio();

    @Test
    default void guardarDosVecesDejaUnaSola() {
        long estudiante = 10L;
        long oferta = 20L;

        repositorio().guardar(estudiante, oferta);
        repositorio().guardar(estudiante, oferta);

        assertThat(repositorio().guardadasPor(estudiante)).containsExactly(oferta);
    }

    @Test
    default void quitarDosVecesNoFallaYNOMezclaEstudiantes() {
        repositorio().guardar(10L, 20L);
        repositorio().guardar(11L, 30L);

        repositorio().quitar(10L, 20L);
        repositorio().quitar(10L, 20L);

        assertThat(repositorio().guardadasPor(10L)).isEmpty();
        assertThat(repositorio().guardadasPor(11L)).containsExactly(30L);
    }
}
