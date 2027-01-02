package ec.edu.uce.camello.cuentas.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

import ec.edu.uce.camello.dominio.cuentas.Rol;
import ec.edu.uce.camello.dominio.errores.CampoInvalido;
import ec.edu.uce.camello.dominio.errores.ErrorDeDatosInvalidos;

/** Reglas puras de cuentas: correo institucional, datos de registro, foto y términos. */
class ReglasDeCuentaTest {

    private static final byte[] FOTO_PNG = imagen("png");
    private static final byte[] FOTO_JPG = imagen("jpg");
    private static final long PESO_VALIDO = FOTO_JPG.length;

    @Test
    void unEstudianteSeRegistraConCorreoDeLaUce() {
        ReglasDeCuenta.CuentaValidada cuenta = ReglasDeCuenta.validarRegistro(
                "ESTUDIANTE", "  Ana Pérez  ", "  Ana@UCE.edu.ec ", "true",
                true, "image/png", PESO_VALIDO, FOTO_PNG);

        assertThat(cuenta.rol()).isEqualTo(Rol.ESTUDIANTE);
        assertThat(cuenta.nombre()).isEqualTo("Ana Pérez");
        assertThat(cuenta.correo()).isEqualTo("ana@uce.edu.ec");
        assertThat(cuenta.extensionDeFoto()).isEqualTo("png");
    }

    @Test
    void unEstudianteNoSeRegistraConOtroCorreo() {
        assertThatThrownBy(() -> ReglasDeCuenta.validarRegistro(
                "ESTUDIANTE", "Ana Pérez", "ana@gmail.com", "true",
                true, "image/jpeg", PESO_VALIDO, FOTO_JPG))
                .isInstanceOfSatisfying(ErrorDeDatosInvalidos.class, error -> {
                    assertThat(error.codigo().name()).isEqualTo("DATOS_INVALIDOS");
                    assertThat(error.campos()).containsExactly(
                            new CampoInvalido("correo", "Usa tu correo @uce.edu.ec"));
                });
    }

    @Test
    void rechazaCorreosParecidosAlInstitucional() {
        for (String correo : List.of(
                "ana@uce.edu.ec.com", "ana@sub.uce.edu.ec", "ana@notuce.edu.ec", "ana@uce.edu")) {
            assertThatThrownBy(() -> ReglasDeCuenta.validarRegistro(
                    "ESTUDIANTE", "Ana Pérez", correo, "true",
                    true, "image/jpeg", PESO_VALIDO, FOTO_JPG))
                    .as("correo %s", correo)
                    .isInstanceOfSatisfying(ErrorDeDatosInvalidos.class, error ->
                            assertThat(error.campos())
                                    .contains(new CampoInvalido("correo", "Usa tu correo @uce.edu.ec")));
        }
    }

    @Test
    void unEmpleadorSeRegistraConCualquierCorreoValido() {
        ReglasDeCuenta.CuentaValidada cuenta = ReglasDeCuenta.validarRegistro(
                "empleador", "Negocio Central", "contacto@negocio.com", "TRUE",
                true, "IMAGE/JPEG; charset=UTF-8", PESO_VALIDO, FOTO_JPG);

        assertThat(cuenta.rol()).isEqualTo(Rol.EMPLEADOR);
        assertThat(cuenta.correo()).isEqualTo("contacto@negocio.com");
        assertThat(cuenta.extensionDeFoto()).isEqualTo("jpg");
    }

    @Test
    void juntaTodosLosErroresDeRegistro() {
        assertThatThrownBy(() -> ReglasDeCuenta.validarRegistro(
                "ADMIN", "A", "no-es-correo", "false",
                true, "image/gif", PESO_VALIDO, FOTO_PNG))
                .isInstanceOfSatisfying(ErrorDeDatosInvalidos.class, error -> {
                    assertThat(error.campos()).extracting(CampoInvalido::campo)
                            .containsExactly("rol", "nombre", "correo", "aceptaTerminos", "foto");
                    assertThat(error.campos()).contains(
                            new CampoInvalido("rol", "Elige si eres estudiante o empleador."),
                            new CampoInvalido("nombre", "Escribe tu nombre y apellido."),
                            new CampoInvalido("correo", "Revisa tu correo."),
                            new CampoInvalido("aceptaTerminos", "Acepta los términos para continuar."),
                            new CampoInvalido("foto", "La foto debe ser JPG o PNG."));
                });
    }

    @Test
    void exigeNombreDentroDelRangoYPermiteLosLimites() {
        ReglasDeCuenta.CuentaValidada minima = ReglasDeCuenta.validarRegistro(
                "EMPLEADOR", "  Al  ", "a@b.co", "true",
                true, "image/jpeg", PESO_VALIDO, FOTO_JPG);
        assertThat(minima.nombre()).isEqualTo("Al");

        ReglasDeCuenta.CuentaValidada maxima = ReglasDeCuenta.validarRegistro(
                "EMPLEADOR", "x".repeat(80), "a@b.co", "true",
                true, "image/jpeg", PESO_VALIDO, FOTO_JPG);
        assertThat(maxima.nombre()).hasSize(80);

        assertThatThrownBy(() -> ReglasDeCuenta.validarRegistro(
                "EMPLEADOR", "x".repeat(81), "a@b.co", "true",
                true, "image/jpeg", PESO_VALIDO, FOTO_JPG))
                .isInstanceOfSatisfying(ErrorDeDatosInvalidos.class, error ->
                        assertThat(error.campos()).containsExactly(
                                new CampoInvalido("nombre", "El nombre admite hasta 80 letras.")));
    }

    @Test
    void revisaElCorreoVacioInvalidoOLargo() {
        assertThatThrownBy(() -> ReglasDeCuenta.validarRegistro(
                "EMPLEADOR", "Nombre", "   ", "true",
                true, "image/jpeg", PESO_VALIDO, FOTO_JPG))
                .isInstanceOfSatisfying(ErrorDeDatosInvalidos.class, error ->
                        assertThat(error.campos()).containsExactly(
                                new CampoInvalido("correo", "Escribe tu correo.")));

        String largo = "a".repeat(115) + "@correo.com";
        assertThatThrownBy(() -> ReglasDeCuenta.validarRegistro(
                "EMPLEADOR", "Nombre", largo, "true",
                true, "image/jpeg", PESO_VALIDO, FOTO_JPG))
                .isInstanceOfSatisfying(ErrorDeDatosInvalidos.class, error ->
                        assertThat(error.campos()).containsExactly(
                                new CampoInvalido("correo", "Revisa tu correo.")));
    }

    @Test
    void exigeAceptarLosTerminos() {
        for (String terminos : new String[] {null, "", "false", "no", "1"}) {
            assertThatThrownBy(() -> ReglasDeCuenta.validarRegistro(
                    "EMPLEADOR", "Nombre", "a@b.co", terminos,
                    true, "image/jpeg", PESO_VALIDO, FOTO_JPG))
                    .as("términos %s", terminos)
                    .isInstanceOfSatisfying(ErrorDeDatosInvalidos.class, error ->
                            assertThat(error.campos()).containsExactly(new CampoInvalido(
                                    "aceptaTerminos", "Acepta los términos para continuar.")));
        }
    }

    @Test
    void exigeUnaFotoJpgOPngDeHastaCincoMegas() {
        assertThatThrownBy(() -> ReglasDeCuenta.validarRegistro(
                "EMPLEADOR", "Nombre", "a@b.co", "true", false, null, 0, null))
                .isInstanceOfSatisfying(ErrorDeDatosInvalidos.class, error ->
                        assertThat(error.campos()).containsExactly(
                                new CampoInvalido("foto", "Sube una foto tuya.")));

        assertThatThrownBy(() -> ReglasDeCuenta.validarRegistro(
                "EMPLEADOR", "Nombre", "a@b.co", "true",
                true, "image/webp", PESO_VALIDO, FOTO_PNG))
                .isInstanceOfSatisfying(ErrorDeDatosInvalidos.class, error ->
                        assertThat(error.campos()).containsExactly(
                                new CampoInvalido("foto", "La foto debe ser JPG o PNG.")));

        assertThatThrownBy(() -> ReglasDeCuenta.validarRegistro(
                "EMPLEADOR", "Nombre", "a@b.co", "true", true, "image/png",
                ReglasDeCuenta.PESO_MAXIMO_FOTO + 1, FOTO_PNG))
                .isInstanceOfSatisfying(ErrorDeDatosInvalidos.class, error ->
                        assertThat(error.campos()).containsExactly(
                                new CampoInvalido("foto", "La foto pesa más de 5 MB.")));

        ReglasDeCuenta.CuentaValidada alLimite = ReglasDeCuenta.validarRegistro(
                "EMPLEADOR", "Nombre", "a@b.co", "true", true, "image/png",
                ReglasDeCuenta.PESO_MAXIMO_FOTO, FOTO_PNG);
        assertThat(alLimite.extensionDeFoto()).isEqualTo("png");
    }

    @Test
    void rechazaUnaFotoCuyoContenidoNoEsUnaImagen() {
        byte[] texto = "esto no es una imagen".getBytes(StandardCharsets.UTF_8);
        assertThatThrownBy(() -> ReglasDeCuenta.validarRegistro(
                "EMPLEADOR", "Nombre", "a@b.co", "true",
                true, "image/jpeg", texto.length, texto))
                .isInstanceOfSatisfying(ErrorDeDatosInvalidos.class, error ->
                        assertThat(error.campos()).containsExactly(
                                new CampoInvalido("foto", "La foto debe ser JPG o PNG.")));

        byte[] soloCabeceraJpg = new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0};
        assertThatThrownBy(() -> ReglasDeCuenta.validarRegistro(
                "EMPLEADOR", "Nombre", "a@b.co", "true",
                true, "image/jpeg", soloCabeceraJpg.length, soloCabeceraJpg))
                .isInstanceOfSatisfying(ErrorDeDatosInvalidos.class, error ->
                        assertThat(error.campos()).containsExactly(
                                new CampoInvalido("foto", "La foto debe ser JPG o PNG.")));
    }

    @Test
    void laExtensionDeLaFotoSaleDelContenidoReal() {
        ReglasDeCuenta.CuentaValidada cuenta = ReglasDeCuenta.validarRegistro(
                "EMPLEADOR", "Nombre", "a@b.co", "true",
                true, "image/jpeg", FOTO_PNG.length, FOTO_PNG);

        assertThat(cuenta.extensionDeFoto()).isEqualTo("png");
    }

    @Test
    void rechazaElCaracterNuloEnNombreYCorreo() {
        String nulo = "\0";
        assertThatThrownBy(() -> ReglasDeCuenta.validarRegistro(
                "EMPLEADOR", "Ana" + nulo + "Pérez", "a@b.co", "true",
                true, "image/jpeg", PESO_VALIDO, FOTO_JPG))
                .isInstanceOfSatisfying(ErrorDeDatosInvalidos.class, error ->
                        assertThat(error.campos()).containsExactly(new CampoInvalido(
                                "nombre", "El texto contiene un carácter no permitido.")));
        assertThatThrownBy(() -> ReglasDeCuenta.validarRegistro(
                "EMPLEADOR", "Ana Pérez", "a" + nulo + "@b.co", "true",
                true, "image/jpeg", PESO_VALIDO, FOTO_JPG))
                .isInstanceOfSatisfying(ErrorDeDatosInvalidos.class, error ->
                        assertThat(error.campos()).containsExactly(
                                new CampoInvalido("correo", "Revisa tu correo.")));
        assertThatThrownBy(() -> ReglasDeCuenta.validarCorreo("per" + nulo + "sona@ejemplo.com"))
                .isInstanceOfSatisfying(ErrorDeDatosInvalidos.class, error ->
                        assertThat(error.campos()).containsExactly(
                                new CampoInvalido("correo", "Revisa tu correo.")));
    }

    @Test
    void validaElCorreoParaPedirCodigo() {
        assertThat(ReglasDeCuenta.validarCorreo("  Persona@Ejemplo.COM ")).isEqualTo("persona@ejemplo.com");

        assertThatThrownBy(() -> ReglasDeCuenta.validarCorreo(null))
                .isInstanceOfSatisfying(ErrorDeDatosInvalidos.class, error ->
                        assertThat(error.campos()).containsExactly(
                                new CampoInvalido("correo", "Escribe tu correo.")));
        assertThatThrownBy(() -> ReglasDeCuenta.validarCorreo("sin-arroba"))
                .isInstanceOfSatisfying(ErrorDeDatosInvalidos.class, error ->
                        assertThat(error.campos()).containsExactly(
                                new CampoInvalido("correo", "Revisa tu correo.")));
    }

    @Test
    void validaElIngresoConCorreoYCodigoDeCuatroNumeros() {
        ReglasDeCuenta.IngresoValidado ingreso = ReglasDeCuenta.validarIngreso(
                "Persona@Ejemplo.com", "0042");
        assertThat(ingreso.correo()).isEqualTo("persona@ejemplo.com");
        assertThat(ingreso.codigo()).isEqualTo("0042");

        for (String codigo : new String[] {null, "", "123", "12345", "abcd", "12a4"}) {
            assertThatThrownBy(() -> ReglasDeCuenta.validarIngreso("persona@ejemplo.com", codigo))
                    .as("código %s", codigo)
                    .isInstanceOfSatisfying(ErrorDeDatosInvalidos.class, error ->
                            assertThat(error.campos()).containsExactly(new CampoInvalido(
                                    "codigo", "Escribe los 4 números del código.")));
        }
    }

    @Test
    void validaElTokenDeRenovacion() {
        assertThat(ReglasDeCuenta.validarRenovacion("  token  ")).isEqualTo("token");
        for (String token : new String[] {null, "", "   "}) {
            assertThatThrownBy(() -> ReglasDeCuenta.validarRenovacion(token))
                    .isInstanceOfSatisfying(ErrorDeDatosInvalidos.class, error ->
                            assertThat(error.campos()).containsExactly(new CampoInvalido(
                                    "tokenDeRenovacion", "Envía el token de renovación.")));
        }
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
