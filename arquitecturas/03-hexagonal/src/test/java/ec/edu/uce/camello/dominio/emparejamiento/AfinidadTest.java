package ec.edu.uce.camello.dominio.emparejamiento;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

class AfinidadTest {

    private final CalculadoraDeAfinidad calculadora = new CalculadoraDeAfinidad();

    private final PerfilParaAfinidad dani = new PerfilParaAfinidad(
            Set.of("Computadoras", "Páginas web", "Excel", "Bases de datos"),
            Map.of("SOPORTE_TECNICO", 1),
            Map.of("ARREGLAR", 3, "CREAR", 1, "ORGANIZAR", 1));

    @Test
    void soporteTecnicoDaSesentaYSiete() {
        var oferta = new OfertaParaAfinidad(
                Set.of("Computadoras", "Redes"), "SOPORTE_TECNICO", 3.1, "ARREGLAR", 3);

        Afinidad afinidad = calculadora.calcular(dani, oferta);

        assertThat(afinidad).isEqualTo(new Afinidad(20, 20, 12, 15));
        assertThat(afinidad.total()).isEqualTo(67);
    }

    @Test
    void paginasWebDaOchentaYUno() {
        var oferta = new OfertaParaAfinidad(
                Set.of("Páginas web"), "PAGINAS_WEB", 0.8, "CREAR", 2);

        Afinidad afinidad = calculadora.calcular(dani, oferta);

        assertThat(afinidad).isEqualTo(new Afinidad(40, 12, 19, 10));
        assertThat(afinidad.total()).isEqualTo(81);
    }

    @Test
    void inventarioDaCincuentaYOcho() {
        var oferta = new OfertaParaAfinidad(
                Set.of("Excel", "Inventario"), "INVENTARIO", 1.0, "ORGANIZAR", 3);

        Afinidad afinidad = calculadora.calcular(dani, oferta);

        assertThat(afinidad).isEqualTo(new Afinidad(20, 12, 18, 8));
        assertThat(afinidad.total()).isEqualTo(58);
    }
}
