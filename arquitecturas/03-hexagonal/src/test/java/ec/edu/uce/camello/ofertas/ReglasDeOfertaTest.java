package ec.edu.uce.camello.ofertas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

import ec.edu.uce.camello.dominio.errores.CampoInvalido;
import ec.edu.uce.camello.dominio.errores.ErrorDeDatosInvalidos;

/** Reglas puras de la oferta y su foto: sin Spring ni base de datos. */
class ReglasDeOfertaTest {

    private static final Set<String> CATEGORIAS = Set.of(
            "SOPORTE_TECNICO", "PAGINAS_WEB", "ENSENANZA", "DATOS", "FOTO_Y_REDES",
            "BIBLIOTECA", "INVENTARIO", "AUDIO", "ATENCION_AL_PUBLICO");
    private static final LocalDate HOY = LocalDate.of(2026, 3, 10);
    private static final byte[] FOTO_PNG = imagen("png");
    private static final byte[] FOTO_JPG = imagen("jpg");

    @Test
    void validaUnaOfertaSemanalYNormalizaLosTextos() {
        OfertaNueva datos = new OfertaNueva(
                "  Soporte tecnico en una libreria  ",
                "  Revisar las computadoras y la red del local.  ",
                List.of(" Limpiar los equipos ", " Revisar la red "),
                "  SOPORTE_TECNICO  ",
                List.of(" Computadoras ", " Redes "),
                new TurnoNuevo("  SEMANAL  ", "  MARTES  ", null, " 14:00 ", " 18:00 "),
                new BigDecimal("15.50"),
                "  EFECTIVO  ");

        ReglasDeOferta.OfertaValidada oferta = ReglasDeOferta.validar(datos, CATEGORIAS, HOY);

        assertThat(oferta.titulo()).isEqualTo("Soporte tecnico en una libreria");
        assertThat(oferta.descripcion()).isEqualTo("Revisar las computadoras y la red del local.");
        assertThat(oferta.tareas()).containsExactly("Limpiar los equipos", "Revisar la red");
        assertThat(oferta.categoria()).isEqualTo("SOPORTE_TECNICO");
        assertThat(oferta.habilidades()).containsExactly("Computadoras", "Redes");
        assertThat(oferta.turno().tipo()).isEqualTo("SEMANAL");
        assertThat(oferta.turno().dia()).isEqualTo("MARTES");
        assertThat(oferta.turno().fecha()).isNull();
        assertThat(oferta.turno().desde()).hasToString("14:00");
        assertThat(oferta.turno().hasta()).hasToString("18:00");
        assertThat(oferta.turno().esDeUnSoloDia()).isFalse();
        assertThat(oferta.pagoPorDia()).isEqualByComparingTo("15.50");
        assertThat(oferta.formaDePago()).isEqualTo("EFECTIVO");
    }

    @Test
    void aceptaUnaOfertaDeUnSoloDiaHoyOFutura() {
        ReglasDeOferta.OfertaValidada hoy = ReglasDeOferta.validar(
                conTurno(new TurnoNuevo("UNICO", null, HOY.toString(), "08:00", "09:30")),
                CATEGORIAS, HOY);
        assertThat(hoy.turno().dia()).isNull();
        assertThat(hoy.turno().fecha()).isEqualTo(HOY);
        assertThat(hoy.turno().esDeUnSoloDia()).isTrue();

        ReglasDeOferta.OfertaValidada futura = ReglasDeOferta.validar(
                conTurno(new TurnoNuevo("UNICO", null, HOY.plusDays(1).toString(), "23:00", "23:30")),
                CATEGORIAS, HOY);
        assertThat(futura.turno().fecha()).isEqualTo(HOY.plusDays(1));
    }

    @Test
    void aceptaTurnosSinTareas() {
        ReglasDeOferta.OfertaValidada sinTareas = ReglasDeOferta.validar(
                conTareas(null), CATEGORIAS, HOY);
        assertThat(sinTareas.tareas()).isEmpty();

        ReglasDeOferta.OfertaValidada vacio = ReglasDeOferta.validar(
                conTareas(List.of()), CATEGORIAS, HOY);
        assertThat(vacio.tareas()).isEmpty();
    }

    @Test
    void exigeTituloDeCincoAOchentaCaracteres() {
        assertCampo(conTitulo(null), "titulo");
        assertCampo(conTitulo(""), "titulo");
        assertCampo(conTitulo("    "), "titulo");
        assertCampo(conTitulo("abcd"), "titulo");
        assertCampo(conTitulo("  abcd  "), "titulo");
        assertCampo(conTitulo("a".repeat(81)), "titulo");

        assertThat(validar(conTitulo("  abcde  ")).titulo()).isEqualTo("abcde");
        assertThat(validar(conTitulo("a".repeat(80))).titulo()).hasSize(80);
    }

    @Test
    void exigeDescripcionDeDiezAQuinientosCaracteres() {
        assertCampo(conDescripcion(null), "descripcion");
        assertCampo(conDescripcion(""), "descripcion");
        assertCampo(conDescripcion("  nueve    "), "descripcion");
        assertCampo(conDescripcion("a".repeat(501)), "descripcion");

        assertThat(validar(conDescripcion("  0123456789  ")).descripcion()).isEqualTo("0123456789");
        assertThat(validar(conDescripcion("a".repeat(500))).descripcion()).hasSize(500);
    }

    @Test
    void exigeHastaSeisTareasDeHastaCientoVeinteCaracteres() {
        assertCampo(conTareas(List.of("1", "2", "3", "4", "5", "6", "7")), "tareas");
        assertCampo(conTareas(List.of("Limpiar", "   ")), "tareas");
        assertCampo(conTareas(List.of("a".repeat(121))), "tareas");

        List<String> seis = List.of("1", "2", "3", "4", "5", "6");
        assertThat(validar(conTareas(seis)).tareas()).containsExactlyElementsOf(seis);
        assertThat(validar(conTareas(List.of(" " + "a".repeat(120) + " "))).tareas())
                .containsExactly("a".repeat(120));
    }

    @Test
    void exigeCategoriaDelCatalogo() {
        assertCampo(conCategoria(null), "categoria");
        assertCampo(conCategoria(""), "categoria");
        assertCampo(conCategoria("PROGRAMACION"), "categoria");
        assertCampo(conCategoria("soporte_tecnico"), "categoria");

        for (String categoria : CATEGORIAS) {
            assertThat(validar(conCategoria("  " + categoria + "  ")).categoria())
                    .isEqualTo(categoria);
        }
    }

    @Test
    void exigeDeUnaACincoHabilidadesUnicasDeHastaVeinticuatroCaracteres() {
        assertCampo(conHabilidades(null), "habilidades");
        assertCampo(conHabilidades(List.of()), "habilidades");
        assertCampo(conHabilidades(List.of("Computadoras", "Redes", "Excel", "Bases de datos", "Audio", "Foto")),
                "habilidades");
        assertCampo(conHabilidades(List.of("a".repeat(25))), "habilidades");
        assertCampo(conHabilidades(List.of("Computadoras", "   ")), "habilidades");
        assertCampo(conHabilidades(List.of("Excel", " excel ")), "habilidades");

        List<String> cinco = List.of("Computadoras", "Redes", "Excel", "Bases de datos", "Audio");
        assertThat(validar(conHabilidades(cinco)).habilidades()).containsExactlyElementsOf(cinco);
        assertThat(validar(conHabilidades(List.of(" " + "a".repeat(24) + " "))).habilidades())
                .containsExactly("a".repeat(24));
    }

    @Test
    void exigeTurnoValidoYSemanalConDiaDelCatalogo() {
        assertCampo(conTurno(null), "turno");
        assertCampo(conTurno(new TurnoNuevo(null, null, null, null, null)),
                "turno.tipo", "turno.desde", "turno.hasta");
        assertCampo(conTurno(new TurnoNuevo("OTRO", "LUNES", null, "08:00", "10:00")), "turno.tipo");
        assertCampo(conTurno(new TurnoNuevo("SEMANAL", null, null, "08:00", "10:00")), "turno.dia");
        assertCampo(conTurno(new TurnoNuevo("SEMANAL", "FESTIVO", null, "08:00", "10:00")), "turno.dia");
        assertCampo(conTurno(new TurnoNuevo("SEMANAL", "miercoles", null, "08:00", "10:00")), "turno.dia");

        for (String dia : ReglasDeOferta.DIAS) {
            assertThat(validar(conTurno(new TurnoNuevo("SEMANAL", dia, null, "08:00", "10:00")))
                    .turno().dia()).isEqualTo(dia);
        }
    }

    @Test
    void exigeFechaValidaYNoPasadaParaUnTurnoDeUnSoloDia() {
        assertCampo(conTurno(new TurnoNuevo("UNICO", null, null, "08:00", "10:00")), "turno.fecha");
        assertCampo(conTurno(new TurnoNuevo("UNICO", null, "", "08:00", "10:00")), "turno.fecha");
        assertCampo(conTurno(new TurnoNuevo("UNICO", null, "10/03/2026", "08:00", "10:00")), "turno.fecha");
        assertCampo(conTurno(new TurnoNuevo("UNICO", null, HOY.minusDays(1).toString(), "08:00", "10:00")),
                "turno.fecha");
    }

    @Test
    void exigeHorasEnPuntoOYMediaConInicioAntesDelFin() {
        for (String horaInvalida : new String[] {null, "", "8:00", "14:15", "24:00", "12:60", "14:00:00", "14"}) {
            assertCampo(conTurno(new TurnoNuevo("SEMANAL", "LUNES", null, horaInvalida, "16:00")),
                    "turno.desde");
            assertCampo(conTurno(new TurnoNuevo("SEMANAL", "LUNES", null, "08:00", horaInvalida)),
                    "turno.hasta");
        }
        assertCampo(conTurno(new TurnoNuevo("SEMANAL", "LUNES", null, "16:00", "16:00")), "turno.hasta");
        assertCampo(conTurno(new TurnoNuevo("SEMANAL", "LUNES", null, "16:30", "16:00")), "turno.hasta");

        ReglasDeOferta.OfertaValidada valida = validar(
                conTurno(new TurnoNuevo("SEMANAL", "LUNES", null, "00:00", "23:30")));
        assertThat(valida.turno().desde()).hasToString("00:00");
        assertThat(valida.turno().hasta()).hasToString("23:30");
    }

    @Test
    void exigePagoPorDiaEntreUnoYQuinientosConHastaDosDecimales() {
        assertCampo(conPago(null), "pagoPorDia");
        assertCampo(conPago(new BigDecimal("0.99")), "pagoPorDia");
        assertCampo(conPago(new BigDecimal("-5")), "pagoPorDia");
        assertCampo(conPago(new BigDecimal("500.01")), "pagoPorDia");
        assertCampo(conPago(new BigDecimal("15.125")), "pagoPorDia");

        assertThat(validar(conPago(new BigDecimal("1"))).pagoPorDia()).isEqualByComparingTo("1");
        assertThat(validar(conPago(new BigDecimal("500"))).pagoPorDia()).isEqualByComparingTo("500");
        assertThat(validar(conPago(new BigDecimal("500.00"))).pagoPorDia()).isEqualByComparingTo("500");
        assertThat(validar(conPago(new BigDecimal("15.5"))).pagoPorDia()).isEqualByComparingTo("15.5");
    }

    @Test
    void exigeFormaDePagoValida() {
        assertCampo(conFormaDePago(null), "formaDePago");
        assertCampo(conFormaDePago(""), "formaDePago");
        assertCampo(conFormaDePago("TARJETA"), "formaDePago");
        assertCampo(conFormaDePago("efectivo"), "formaDePago");

        assertThat(validar(conFormaDePago("TRANSFERENCIA")).formaDePago()).isEqualTo("TRANSFERENCIA");
        assertThat(validar(conFormaDePago("EFECTIVO")).formaDePago()).isEqualTo("EFECTIVO");
    }

    @Test
    void rechazaElCaracterNuloEnTituloDescripcionTareasYHabilidades() {
        String nulo = "\0";
        assertCaracterNulo(conTitulo("Soporte" + nulo + " técnico"), "titulo");
        assertCaracterNulo(conDescripcion("Revisar" + nulo + " la red del local."), "descripcion");
        assertCaracterNulo(conTareas(List.of("Limpiar" + nulo + " los equipos")), "tareas");
        assertCaracterNulo(conHabilidades(List.of("Computa" + nulo + "doras", "Redes")), "habilidades");
    }

    @Test
    void informaTodosLosCamposInvalidosJuntos() {
        OfertaNueva datos = new OfertaNueva(
                "abc", "corta", List.of("1", "2", "3", "4", "5", "6", "7"), "NO_EXISTE",
                List.of("Excel", "excel"), new TurnoNuevo("SEMANAL", "FESTIVO", null, "18:00", "14:00"),
                BigDecimal.ZERO, "TARJETA");

        assertThatThrownBy(() -> ReglasDeOferta.validar(datos, CATEGORIAS, HOY))
                .isInstanceOfSatisfying(ErrorDeDatosInvalidos.class, error ->
                        assertThat(error.campos()).extracting(CampoInvalido::campo)
                                .containsExactlyInAnyOrder(
                                        "titulo", "descripcion", "tareas", "categoria", "habilidades",
                                        "turno.dia", "turno.hasta", "pagoPorDia", "formaDePago"));
    }

    @Test
    void aceptaDatosNulosSinRomper() {
        assertThatThrownBy(() -> ReglasDeOferta.validar(null, CATEGORIAS, HOY))
                .isInstanceOfSatisfying(ErrorDeDatosInvalidos.class, error ->
                        assertThat(error.campos()).extracting(CampoInvalido::campo)
                                .contains("titulo", "descripcion", "categoria", "habilidades",
                                        "turno", "pagoPorDia", "formaDePago"));
    }

    @Test
    void validaLaFotoJpgOPngDeHastaCincoMegas() {
        assertThat(ReglasDeOferta.validarFoto("image/png", FOTO_PNG.length, FOTO_PNG)).isEqualTo("png");
        assertThat(ReglasDeOferta.validarFoto("image/jpeg", FOTO_JPG.length, FOTO_JPG)).isEqualTo("jpg");
        assertThat(ReglasDeOferta.validarFoto("image/png; charset=binary", FOTO_PNG.length, FOTO_PNG))
                .isEqualTo("png");

        assertFotoInvalida(null, 0, null, "Sube una foto de la oferta.");
        assertFotoInvalida("image/png", 0, new byte[0], "Sube una foto de la oferta.");
        assertFotoInvalida("image/webp", FOTO_PNG.length, FOTO_PNG, "La foto debe ser JPG o PNG.");
        assertFotoInvalida(null, FOTO_PNG.length, FOTO_PNG, "La foto debe ser JPG o PNG.");
        assertFotoInvalida("image/png", ReglasDeOferta.PESO_MAXIMO_FOTO + 1, FOTO_PNG,
                "La foto pesa más de 5 MB.");

        assertThat(ReglasDeOferta.validarFoto(
                "image/png", ReglasDeOferta.PESO_MAXIMO_FOTO, FOTO_PNG)).isEqualTo("png");
    }

    @Test
    void rechazaUnaFotoCuyoContenidoNoEsUnaImagen() {
        byte[] texto = "esto no es una imagen".getBytes(StandardCharsets.UTF_8);
        assertFotoInvalida("image/png", texto.length, texto, "La foto debe ser JPG o PNG.");

        byte[] soloCabecera = new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0};
        assertFotoInvalida("image/jpeg", soloCabecera.length, soloCabecera, "La foto debe ser JPG o PNG.");
    }

    @Test
    void laExtensionDeLaFotoSaleDelContenidoReal() {
        assertThat(ReglasDeOferta.validarFoto("image/jpeg", FOTO_PNG.length, FOTO_PNG)).isEqualTo("png");
        assertThat(ReglasDeOferta.validarFoto("image/png", FOTO_JPG.length, FOTO_JPG)).isEqualTo("jpg");
    }

    private static void assertFotoInvalida(
            String tipo, long peso, byte[] contenido, String mensaje) {
        assertThatThrownBy(() -> ReglasDeOferta.validarFoto(tipo, peso, contenido))
                .isInstanceOfSatisfying(ErrorDeDatosInvalidos.class, error ->
                        assertThat(error.campos()).containsExactly(new CampoInvalido("foto", mensaje)));
    }

    private static void assertCampo(OfertaNueva datos, String... campos) {
        assertThatThrownBy(() -> ReglasDeOferta.validar(datos, CATEGORIAS, HOY))
                .isInstanceOfSatisfying(ErrorDeDatosInvalidos.class, error ->
                        assertThat(error.campos()).extracting(CampoInvalido::campo)
                                .contains(campos));
    }

    private static void assertCaracterNulo(OfertaNueva datos, String campo) {
        assertThatThrownBy(() -> ReglasDeOferta.validar(datos, CATEGORIAS, HOY))
                .isInstanceOfSatisfying(ErrorDeDatosInvalidos.class, error -> {
                    assertThat(error.codigo().name()).isEqualTo("DATOS_INVALIDOS");
                    assertThat(error.campos()).containsExactly(
                            new CampoInvalido(campo, "El texto contiene un carácter no permitido."));
                });
    }

    private static ReglasDeOferta.OfertaValidada validar(OfertaNueva datos) {
        return ReglasDeOferta.validar(datos, CATEGORIAS, HOY);
    }

    private static OfertaNueva base() {
        return new OfertaNueva(
                "Soporte tecnico en una libreria",
                "Revisar las computadoras y la red del local.",
                List.of("Limpiar los equipos", "Revisar la red"),
                "SOPORTE_TECNICO",
                List.of("Computadoras", "Redes"),
                new TurnoNuevo("SEMANAL", "MARTES", null, "14:00", "18:00"),
                new BigDecimal("15"),
                "EFECTIVO");
    }

    private static OfertaNueva conTitulo(String titulo) {
        OfertaNueva b = base();
        return new OfertaNueva(titulo, b.descripcion(), b.tareas(), b.categoria(), b.habilidades(),
                b.turno(), b.pagoPorDia(), b.formaDePago());
    }

    private static OfertaNueva conDescripcion(String descripcion) {
        OfertaNueva b = base();
        return new OfertaNueva(b.titulo(), descripcion, b.tareas(), b.categoria(), b.habilidades(),
                b.turno(), b.pagoPorDia(), b.formaDePago());
    }

    private static OfertaNueva conTareas(List<String> tareas) {
        OfertaNueva b = base();
        return new OfertaNueva(b.titulo(), b.descripcion(), tareas, b.categoria(), b.habilidades(),
                b.turno(), b.pagoPorDia(), b.formaDePago());
    }

    private static OfertaNueva conCategoria(String categoria) {
        OfertaNueva b = base();
        return new OfertaNueva(b.titulo(), b.descripcion(), b.tareas(), categoria, b.habilidades(),
                b.turno(), b.pagoPorDia(), b.formaDePago());
    }

    private static OfertaNueva conHabilidades(List<String> habilidades) {
        OfertaNueva b = base();
        return new OfertaNueva(b.titulo(), b.descripcion(), b.tareas(), b.categoria(), habilidades,
                b.turno(), b.pagoPorDia(), b.formaDePago());
    }

    private static OfertaNueva conTurno(TurnoNuevo turno) {
        OfertaNueva b = base();
        return new OfertaNueva(b.titulo(), b.descripcion(), b.tareas(), b.categoria(), b.habilidades(),
                turno, b.pagoPorDia(), b.formaDePago());
    }

    private static OfertaNueva conPago(BigDecimal pagoPorDia) {
        OfertaNueva b = base();
        return new OfertaNueva(b.titulo(), b.descripcion(), b.tareas(), b.categoria(), b.habilidades(),
                b.turno(), pagoPorDia, b.formaDePago());
    }

    private static OfertaNueva conFormaDePago(String formaDePago) {
        OfertaNueva b = base();
        return new OfertaNueva(b.titulo(), b.descripcion(), b.tareas(), b.categoria(), b.habilidades(),
                b.turno(), b.pagoPorDia(), formaDePago);
    }

    private static byte[] imagen(String formato) {
        BufferedImage imagen = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        try (ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
            if (!ImageIO.write(imagen, formato, salida)) {
                throw new IllegalStateException("No se pudo crear la imagen de prueba: " + formato);
            }
            return salida.toByteArray();
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }
}
