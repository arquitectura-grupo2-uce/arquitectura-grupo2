package ec.edu.uce.camello.adaptador.salida;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalTime;

import org.junit.jupiter.api.Test;

import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.OcupacionRepositorio;
import ec.edu.uce.camello.dominio.ofertas.Turno;

/** Contrato que debe cumplir cualquier adaptador de {@link OcupacionRepositorio}. */
public interface ContratoDeOcupacionRepositorio {

    OcupacionRepositorio repositorio();

    @Test
    default void ocuparEsIdempotenteYGuardaTurnosSemanalesYUnicos() {
        Turno semanal = new Turno("SEMANAL", "MARTES", null, LocalTime.of(14, 0), LocalTime.of(18, 0));
        Turno unico = new Turno("UNICO", null, LocalDate.of(2027, 2, 10), LocalTime.of(9, 0), LocalTime.of(12, 0));

        repositorio().ocupar(1L, 100L, "Soporte técnico", semanal);
        repositorio().ocupar(1L, 100L, "Soporte técnico", semanal);
        repositorio().ocupar(1L, 101L, "Inventario único", unico);

        assertThat(repositorio().trabajosDe(1L)).hasSize(2);
        assertThat(repositorio().trabajosDe(2L)).isEmpty();
    }

    @Test
    default void liberarEsIdempotenteYSoloQuitaEseTrabajo() {
        Turno semanal = new Turno("SEMANAL", "LUNES", null, LocalTime.of(8, 0), LocalTime.of(12, 0));
        repositorio().ocupar(1L, 200L, "Trabajo uno", semanal);
        repositorio().ocupar(1L, 201L, "Trabajo dos", semanal);

        repositorio().liberar(200L);
        repositorio().liberar(200L);

        assertThat(repositorio().trabajosDe(1L))
                .extracting(o -> o.nombre())
                .containsExactly("Trabajo dos");
    }
}
