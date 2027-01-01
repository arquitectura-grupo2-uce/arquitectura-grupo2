package ec.edu.uce.camello.aplicacion.emparejamiento;

import static ec.edu.uce.camello.aplicacion.CamelloEnMemoria.DANI;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ec.edu.uce.camello.aplicacion.CamelloEnMemoria;
import ec.edu.uce.camello.dominio.emparejamiento.FiltroDeRecomendaciones;
import ec.edu.uce.camello.dominio.errores.CodigoDeError;
import ec.edu.uce.camello.dominio.errores.ErrorDeNegocio;

class RecomendacionesEnMemoriaTest {

    private CamelloEnMemoria camello;

    @BeforeEach
    void publicarOfertas() {
        camello = new CamelloEnMemoria();
        camello.publicar(10, "Choca con la clase", "LUNES", 8, 10);
        camello.publicar(11, "Página de la librería", "MARTES", 10, 12);
        camello.publicar(12, "Soporte técnico", "JUEVES", 10, 12);
    }

    @Test
    void primeroSalenLasQueCaben() {
        assertThat(listar(new FiltroDeRecomendaciones(null, false, false, false))).containsExactly(11L, 12L, 10L);
        assertThat(listar(new FiltroDeRecomendaciones(null, true, false, false))).containsExactly(11L, 12L);
    }

    @Test
    void buscaSinImportarTildesNiMayusculas() {
        assertThat(listar(new FiltroDeRecomendaciones("PAGINA", false, false, false))).containsExactly(11L);
    }

    @Test
    void guardarYQuitarCambiaElFiltroDeGuardadas() {
        FiltroDeRecomendaciones soloGuardadas = new FiltroDeRecomendaciones(null, false, false, true);

        camello.guardar.guardar(DANI, 12);
        assertThat(listar(soloGuardadas)).containsExactly(12L);

        camello.guardar.quitar(DANI, 12);
        assertThat(listar(soloGuardadas)).isEmpty();
    }

    @Test
    void sinPerfilNoHayRecomendaciones() {
        assertThatThrownBy(() -> camello.recomendaciones.ver(99, 10))
                .isInstanceOfSatisfying(ErrorDeNegocio.class,
                        error -> assertThat(error.codigo()).isEqualTo(CodigoDeError.PERFIL_INCOMPLETO));
    }

    private List<Long> listar(FiltroDeRecomendaciones filtro) {
        return camello.recomendaciones.listar(DANI, filtro, 0, 20).elementos().stream()
                .map(recomendacion -> recomendacion.oferta().id())
                .toList();
    }
}
