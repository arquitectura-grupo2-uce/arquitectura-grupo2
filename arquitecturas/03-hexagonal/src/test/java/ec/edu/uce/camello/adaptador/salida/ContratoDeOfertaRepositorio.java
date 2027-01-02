package ec.edu.uce.camello.adaptador.salida;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

import ec.edu.uce.camello.dominio.errores.CodigoDeError;
import ec.edu.uce.camello.dominio.errores.ErrorDeNegocio;
import ec.edu.uce.camello.dominio.ofertas.Oferta;
import ec.edu.uce.camello.dominio.ofertas.Turno;
import ec.edu.uce.camello.ofertas.OfertaRepositorio;
import ec.edu.uce.camello.ofertas.ReglasDeOferta;

/** Contrato que debe cumplir cualquier adaptador de {@link OfertaRepositorio}. */
public interface ContratoDeOfertaRepositorio {

    OfertaRepositorio repositorio();

    long crearNegocio();

    @Test
    default void creaYConsultaPorIdYPorColeccionConservandoOrden() {
        long negocio = crearNegocio();
        ReglasDeOferta.OfertaValidada datos = ofertaValida("Soporte técnico en campus");

        long id = repositorio().crear(negocio, datos);

        Oferta creada = repositorio().buscarPorId(id).orElseThrow();
        assertThat(creada.id()).isEqualTo(id);
        assertThat(creada.negocioId()).isEqualTo(negocio);
        assertThat(creada.titulo()).isEqualTo("Soporte técnico en campus");
        assertThat(creada.habilidades()).containsExactly("Computadoras", "Redes");
        assertThat(creada.tareas()).containsExactly("Instalar sistema", "Revisar cables");
        assertThat(creada.estado()).isEqualTo(Oferta.PUBLICADA);
        assertThat(repositorio().buscarPorIds(List.of(id))).extracting(Oferta::id).containsExactly(id);
        assertThat(repositorio().buscarPorIds(List.of())).isEmpty();
        assertThat(repositorio().idsDelNegocio(negocio)).containsExactly(id);
    }

    @Test
    default void listaConPaginacionYCuentaDelNegocio() {
        long negocio = crearNegocio();
        long id1 = repositorio().crear(negocio, ofertaValida("Oferta primera"));
        long id2 = repositorio().crear(negocio, ofertaValida("Oferta segunda"));
        long id3 = repositorio().crear(negocio, ofertaValida("Oferta tercera"));

        assertThat(repositorio().contarDelNegocio(negocio)).isEqualTo(3);
        List<Oferta> primeraPagina = repositorio().listarDelNegocio(negocio, 0, 2);
        List<Oferta> segundaPagina = repositorio().listarDelNegocio(negocio, 1, 2);
        assertThat(primeraPagina).hasSize(2);
        assertThat(segundaPagina).hasSize(1);

        Set<Long> vistas = new HashSet<>();
        primeraPagina.forEach(o -> vistas.add(o.id()));
        segundaPagina.forEach(o -> vistas.add(o.id()));
        assertThat(vistas).containsExactlyInAnyOrder(id1, id2, id3);
    }

    @Test
    default void cambiarEstadoEsIdempotenteYFiltraConsultarPublicadas() {
        long negocio = crearNegocio();
        long id = repositorio().crear(negocio, ofertaValida("Oferta por cerrar"));

        assertThat(repositorio().consultarPublicadas()).extracting(Oferta::id).contains(id);

        repositorio().cambiarEstado(id, Oferta.CERRADA);
        repositorio().cambiarEstado(id, Oferta.CERRADA);
        assertThat(repositorio().buscarPorId(id).orElseThrow().estado()).isEqualTo(Oferta.CERRADA);
        assertThat(repositorio().consultarPublicadas()).extracting(Oferta::id).doesNotContain(id);

        repositorio().cambiarEstado(id, Oferta.PUBLICADA);
        repositorio().cambiarEstado(id, Oferta.PUBLICADA);
        assertThat(repositorio().buscarPorId(id).orElseThrow().estado()).isEqualTo(Oferta.PUBLICADA);
    }

    @Test
    default void cambiarFotoDevuelveLaAnteriorYRechazaSiNoExiste() {
        long negocio = crearNegocio();
        long id = repositorio().crear(negocio, ofertaValida("Oferta con fotos"));

        assertThat(repositorio().cambiarFoto(id, "/fotos/uno.png")).isEmpty();
        assertThat(repositorio().cambiarFoto(id, "/fotos/dos.png")).contains("/fotos/uno.png");
        assertThat(repositorio().buscarPorId(id).orElseThrow().fotoUrl()).isEqualTo("/fotos/dos.png");

        assertThatThrownBy(() -> repositorio().cambiarFoto(999_999_999L, "/fotos/nada.png"))
                .isInstanceOf(ErrorDeNegocio.class)
                .satisfies(error -> assertThat(((ErrorDeNegocio) error).codigo())
                        .isEqualTo(CodigoDeError.NO_EXISTE));
    }

    @Test
    default void cambiarFotoEnParaleloConservaTodasLasRutasAnterioresYSoloDejaLaGanadora() throws Exception {
        long negocio = crearNegocio();
        long id = repositorio().crear(negocio, ofertaValida("Oferta foto concurrente"));
        repositorio().cambiarFoto(id, "/fotos/inicial.png");

        List<Optional<String>> anteriores = ConcurrenciaDeContrato.ejecutarEnParalelo(
                () -> repositorio().cambiarFoto(id, "/fotos/foto-a.png"),
                () -> repositorio().cambiarFoto(id, "/fotos/foto-b.png"));

        String fotoFinal = repositorio().buscarPorId(id).orElseThrow().fotoUrl();
        assertThat(fotoFinal).isIn("/fotos/foto-a.png", "/fotos/foto-b.png");

        List<String> devueltas = new ArrayList<>();
        anteriores.forEach(opt -> devueltas.add(opt.orElseThrow()));
        assertThat(devueltas).contains("/fotos/inicial.png");
        String segunda = fotoFinal.equals("/fotos/foto-a.png") ? "/fotos/foto-b.png" : "/fotos/foto-a.png";
        assertThat(devueltas).containsExactlyInAnyOrder("/fotos/inicial.png", segunda);
    }

    private static ReglasDeOferta.OfertaValidada ofertaValida(String titulo) {
        return new ReglasDeOferta.OfertaValidada(
                titulo,
                "Descripción suficientemente larga para la prueba.",
                List.of("Instalar sistema", "Revisar cables"),
                "SOPORTE_TECNICO",
                List.of("Computadoras", "Redes"),
                new Turno("SEMANAL", "MARTES", null, LocalTime.of(14, 0), LocalTime.of(18, 0)),
                new BigDecimal("15.00"),
                "EFECTIVO");
    }
}
