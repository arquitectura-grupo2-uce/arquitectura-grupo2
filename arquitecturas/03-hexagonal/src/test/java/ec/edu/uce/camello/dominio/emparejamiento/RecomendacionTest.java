package ec.edu.uce.camello.dominio.emparejamiento;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import ec.edu.uce.camello.dominio.ofertas.Oferta;
import ec.edu.uce.camello.dominio.ofertas.Turno;

class RecomendacionTest {

    private static final Choque CON_UNA_CLASE = new Choque(TipoDeOcupacion.CLASE, "Programación Web");

    @Test
    void ordenaPorLasQueCabenLuegoAfinidadYLuegoId() {
        Recomendacion choca = recomendacion(1, CON_UNA_CLASE, 40);
        Recomendacion empateMayor = recomendacion(4, null, 20);
        Recomendacion empateMenor = recomendacion(3, null, 20);
        Recomendacion mejor = recomendacion(5, null, 30);

        assertThat(List.of(choca, empateMayor, empateMenor, mejor).stream().sorted(Recomendacion.ORDEN))
                .containsExactly(mejor, empateMenor, empateMayor, choca);
    }

    @Test
    void buscaSinTildesNiMayusculasEnTituloBarrioYNegocio() {
        Recomendacion oferta = recomendacion(1, null, 20);

        assertThat(filtro("paginas").deja(oferta, List.of())).isTrue();
        assertThat(filtro("LA GASCA").deja(oferta, List.of())).isTrue();
        assertThat(filtro("libreria").deja(oferta, List.of())).isTrue();
        assertThat(filtro("cocina").deja(oferta, List.of())).isFalse();
    }

    @Test
    void losFiltrosSeSuman() {
        Recomendacion cabe = recomendacion(1, null, 20);
        Recomendacion choca = recomendacion(2, CON_UNA_CLASE, 20);
        FiltroDeRecomendaciones filtro = new FiltroDeRecomendaciones(null, true, true, false);

        assertThat(filtro.deja(cabe, List.of("Páginas web"))).isTrue();
        assertThat(filtro.deja(cabe, List.of("Audio"))).isFalse();
        assertThat(filtro.deja(choca, List.of("Páginas web"))).isFalse();
    }

    @Test
    void laPaginaGuardaElTotalDeTodas() {
        List<Recomendacion> todas = List.of(
                recomendacion(1, null, 20), recomendacion(2, null, 20), recomendacion(3, null, 20));

        PaginaDeRecomendaciones segunda = PaginaDeRecomendaciones.cortar(todas, 1, 2);

        assertThat(segunda.total()).isEqualTo(3);
        assertThat(segunda.elementos()).containsExactly(todas.get(2));
        assertThat(PaginaDeRecomendaciones.cortar(todas, 9, 2).elementos()).isEmpty();
    }

    private static FiltroDeRecomendaciones filtro(String texto) {
        return new FiltroDeRecomendaciones(texto, false, false, false);
    }

    private static Recomendacion recomendacion(long id, Choque choque, int habilidades) {
        Turno turno = new Turno("SEMANAL", "LUNES", null, LocalTime.of(9, 0), LocalTime.of(11, 0));
        Oferta oferta = new Oferta(id, Oferta.PUBLICADA, 1, "Librería El Portal", "La Gasca",
                "Páginas web para la librería", "Armar la página.", List.of(), "PAGINAS_WEB",
                List.of("Páginas web"), turno, BigDecimal.TEN, null, "EFECTIVO", null, Instant.EPOCH);
        return new Recomendacion(oferta, choque, new Afinidad(habilidades, 12, 10, 4), false, false);
    }
}
