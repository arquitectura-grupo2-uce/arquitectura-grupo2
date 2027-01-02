package ec.edu.uce.camello.dominio.emparejamiento;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;

import org.junit.jupiter.api.Test;

class CalculadoraDeAfinidadTest {

    private final CalculadoraDeAfinidad calculadora = new CalculadoraDeAfinidad();

    private final Set<String> habilidadesDeDani = Set.of(
            "Computadoras", "Páginas web", "Excel", "Bases de datos");

    @Test
    void daCuarentaSiTieneTodasLasHabilidades() {
        assertThat(puntos(Set.of("Páginas web"))).isEqualTo(40);
    }

    @Test
    void daLaMitadSiTieneLaMitad() {
        assertThat(puntos(Set.of("Computadoras", "Redes"))).isEqualTo(20);
    }

    @Test
    void daElMinimoSiLaOfertaNoPideHabilidades() {
        assertThat(puntos(Set.of())).isEqualTo(12);
    }

    @Test
    void redondeaAlEnteroMasCercano() {
        assertThat(puntos(Set.of("Computadoras", "Excel", "Redes"))).isEqualTo(27);
    }

    @Test
    void daDoceComoMinimo() {
        assertThat(puntos(Set.of("Fotografía"))).isEqualTo(12);
    }

    @Test
    void laExperienciaSubeConLosTrabajosTerminados() {
        assertThat(calculadora.puntosPorExperiencia(0)).isEqualTo(12);
        assertThat(calculadora.puntosPorExperiencia(1)).isEqualTo(20);
        assertThat(calculadora.puntosPorExperiencia(2)).isEqualTo(25);
        assertThat(calculadora.puntosPorExperiencia(7)).isEqualTo(25);
    }

    @Test
    void laCercaniaBajaTresPuntosPorKilometro() {
        assertThat(calculadora.puntosPorCercania(0.8)).isEqualTo(19);
        assertThat(calculadora.puntosPorCercania(1.0)).isEqualTo(18);
        assertThat(calculadora.puntosPorCercania(3.1)).isEqualTo(12);
    }

    @Test
    void laCercaniaSeQuedaEntreSeisYVeinte() {
        assertThat(calculadora.puntosPorCercania(0)).isEqualTo(20);
        assertThat(calculadora.puntosPorCercania(15)).isEqualTo(6);
    }

    @Test
    void losGustosSubenConLasVecesQueLoEligio() {
        assertThat(calculadora.puntosPorGustos(0, 3)).isEqualTo(4);
        assertThat(calculadora.puntosPorGustos(1, 3)).isEqualTo(8);
        assertThat(calculadora.puntosPorGustos(1, 2)).isEqualTo(10);
        assertThat(calculadora.puntosPorGustos(3, 3)).isEqualTo(15);
    }

    private int puntos(Set<String> pedidas) {
        return calculadora.puntosPorHabilidades(pedidas, habilidadesDeDani);
    }
}
