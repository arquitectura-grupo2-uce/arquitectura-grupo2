package ec.edu.uce.camello.cuentas.seguridad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

import org.junit.jupiter.api.Test;

import ec.edu.uce.camello.cuentas.dominio.Huellas;
import ec.edu.uce.camello.dominio.cuentas.Rol;
import ec.edu.uce.camello.dominio.errores.CodigoDeError;
import ec.edu.uce.camello.dominio.errores.ErrorDeNegocio;

/** Pruebas puras de los JWT propios (HS256) y las huellas HMAC. */
class TokensDeSesionTest {

    private static final String SECRETO = "secreto-de-prueba-con-mas-de-32-bytes-2026";
    private static final String OTRO_SECRETO = "otro-secreto-de-prueba-con-32-bytes-2026!!";
    private static final Instant AHORA = Instant.parse("2026-01-15T12:00:00Z");

    private final TokensDeSesion tokens = new TokensDeSesion(SECRETO);

    @Test
    void emiteYVerificaUnTokenDeAccesoDeUnaHora() {
        TokensDeSesion.TokenEmitido emitido = tokens.emitirAcceso(7L, 42L, Rol.ESTUDIANTE, AHORA);

        assertThat(emitido.venceEn()).isEqualTo(AHORA.plus(Duration.ofHours(1)));
        assertThat(emitido.token().split("\\.")).hasSize(3);

        TokensDeSesion.TokenDeAcceso verificado = tokens.verificarAcceso(emitido.token(), AHORA);
        assertThat(verificado.cuentaId()).isEqualTo(7L);
        assertThat(verificado.sesionId()).isEqualTo(42L);
        assertThat(verificado.rol()).isEqualTo(Rol.ESTUDIANTE);
        assertThat(verificado.venceEn()).isEqualTo(emitido.venceEn());

        assertThat(tokens.verificarAcceso(
                emitido.token(), AHORA.plus(Duration.ofHours(1)).minusSeconds(1)).cuentaId())
                .isEqualTo(7L);
    }

    @Test
    void emiteYVerificaUnTokenDeRenovacionDeTreintaDias() {
        TokensDeSesion.TokenEmitido emitido = tokens.emitirRenovacion(7L, 42L, AHORA);

        assertThat(emitido.venceEn()).isEqualTo(AHORA.plus(Duration.ofDays(30)));
        TokensDeSesion.TokenDeRenovacion verificado = tokens.verificarRenovacion(emitido.token(), AHORA);
        assertThat(verificado.cuentaId()).isEqualTo(7L);
        assertThat(verificado.sesionId()).isEqualTo(42L);
        assertThat(verificado.venceEn()).isEqualTo(emitido.venceEn());
    }

    @Test
    void cadaEmisionEsDistintaAunqueSeanDelMismoSegundo() {
        assertThat(tokens.emitirAcceso(7L, 42L, Rol.ESTUDIANTE, AHORA).token())
                .isNotEqualTo(tokens.emitirAcceso(7L, 42L, Rol.ESTUDIANTE, AHORA).token());
        assertThat(tokens.emitirRenovacion(7L, 42L, AHORA).token())
                .isNotEqualTo(tokens.emitirRenovacion(7L, 42L, AHORA).token());
    }

    @Test
    void rechazaUnTokenDeAccesoVencido() {
        String token = tokens.emitirAcceso(7L, 42L, Rol.ESTUDIANTE, AHORA).token();

        assertThatThrownBy(() -> tokens.verificarAcceso(token, AHORA.plus(Duration.ofHours(1))))
                .isInstanceOfSatisfying(ErrorDeNegocio.class, error -> {
                    assertThat(error.codigo()).isEqualTo(CodigoDeError.SIN_SESION);
                    assertThat(error.getMessage()).isEqualTo("Inicia sesión para continuar.");
                });
    }

    @Test
    void rechazaUnTokenDeRenovacionVencido() {
        String token = tokens.emitirRenovacion(7L, 42L, AHORA).token();

        assertThatThrownBy(() -> tokens.verificarRenovacion(token, AHORA.plus(Duration.ofDays(30))))
                .isInstanceOfSatisfying(ErrorDeNegocio.class, error ->
                        assertThat(error.codigo()).isEqualTo(CodigoDeError.SIN_SESION));
    }

    @Test
    void noAceptaUnTokenDeRenovacionComoTokenDeAccesoNiAlReves() {
        String acceso = tokens.emitirAcceso(7L, 42L, Rol.EMPLEADOR, AHORA).token();
        String renovacion = tokens.emitirRenovacion(7L, 42L, AHORA).token();

        assertThatThrownBy(() -> tokens.verificarRenovacion(acceso, AHORA))
                .isInstanceOfSatisfying(ErrorDeNegocio.class, error ->
                        assertThat(error.codigo()).isEqualTo(CodigoDeError.SIN_SESION));
        assertThatThrownBy(() -> tokens.verificarAcceso(renovacion, AHORA))
                .isInstanceOfSatisfying(ErrorDeNegocio.class, error ->
                        assertThat(error.codigo()).isEqualTo(CodigoDeError.SIN_SESION));
    }

    @Test
    void rechazaTokensManipuladosOFirmadosConOtroSecreto() {
        String valido = tokens.emitirAcceso(7L, 42L, Rol.ESTUDIANTE, AHORA).token();
        String[] partes = valido.split("\\.");

        String cuerpoAlterado = Base64.getUrlEncoder().withoutPadding().encodeToString(
                new String(Base64.getUrlDecoder().decode(partes[1]), StandardCharsets.UTF_8)
                        .replace("\"ESTUDIANTE\"", "\"EMPLEADOR\"")
                        .getBytes(StandardCharsets.UTF_8));
        String manipulado = partes[0] + "." + cuerpoAlterado + "." + partes[2];

        assertThatThrownBy(() -> tokens.verificarAcceso(manipulado, AHORA))
                .isInstanceOfSatisfying(ErrorDeNegocio.class, error ->
                        assertThat(error.codigo()).isEqualTo(CodigoDeError.SIN_SESION));

        String conOtroSecreto = new TokensDeSesion(OTRO_SECRETO).emitirAcceso(7L, 42L, Rol.ESTUDIANTE, AHORA).token();
        assertThatThrownBy(() -> tokens.verificarAcceso(conOtroSecreto, AHORA))
                .isInstanceOfSatisfying(ErrorDeNegocio.class, error ->
                        assertThat(error.codigo()).isEqualTo(CodigoDeError.SIN_SESION));
    }

    @Test
    void rechazaTokensNulosVaciosOMalFormados() {
        for (String token : new String[] {null, "", "   ", "abc", "a.b", "a.b.c", "a.b.c.d", "..", "x.y.z"}) {
            assertThatThrownBy(() -> tokens.verificarAcceso(token, AHORA))
                    .as("token %s", token)
                    .isInstanceOfSatisfying(ErrorDeNegocio.class, error ->
                            assertThat(error.codigo()).isEqualTo(CodigoDeError.SIN_SESION));
        }
    }

    @Test
    void exigeUnSecretoDeAlMenos32Bytes() {
        assertThatThrownBy(() -> new TokensDeSesion("corto"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TokensDeSesion(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TokensDeSesion("a".repeat(31)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(new TokensDeSesion("a".repeat(32))).isNotNull();
    }

    @Test
    void lasHuellasUsanHmacSha256YDominiosDistintos() {
        String huellaCodigo = tokens.huellaDeCodigo("1234");
        String huellaRenovacion = tokens.huellaDeRenovacion("1234");

        assertThat(huellaCodigo).matches("[0-9a-f]{64}").doesNotContain("1234");
        assertThat(huellaRenovacion).matches("[0-9a-f]{64}").doesNotContain("1234");
        assertThat(huellaCodigo).isEqualTo(tokens.huellaDeCodigo("1234"));
        assertThat(huellaCodigo).isNotEqualTo(tokens.huellaDeCodigo("4321"));
        assertThat(huellaCodigo).isNotEqualTo(huellaRenovacion);
        assertThat(Huellas.hmacSha256Hex(SECRETO.getBytes(StandardCharsets.UTF_8), "codigo:1234"))
                .isEqualTo(huellaCodigo);
        assertThat(Huellas.coinciden(huellaCodigo, tokens.huellaDeCodigo("1234"))).isTrue();
        assertThat(Huellas.coinciden(huellaCodigo, tokens.huellaDeCodigo("4321"))).isFalse();
        assertThat(Huellas.coinciden(null, huellaCodigo)).isFalse();
    }
}
