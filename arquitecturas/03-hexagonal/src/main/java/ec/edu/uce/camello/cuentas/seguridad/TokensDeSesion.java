package ec.edu.uce.camello.cuentas.seguridad;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import ec.edu.uce.camello.cuentas.dominio.Huellas;
import ec.edu.uce.camello.cuentas.dominio.ReglasDeSesion;
import ec.edu.uce.camello.dominio.cuentas.Rol;
import ec.edu.uce.camello.dominio.errores.CodigoDeError;
import ec.edu.uce.camello.dominio.errores.ErrorDeNegocio;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Emite y verifica los JWT de acceso y de renovación con HMAC-SHA256 usando solo el JDK. */
public class TokensDeSesion {

    private static final String ALGORITMO = "HS256";
    private static final String TIPO_ACCESO = "acceso";
    private static final String TIPO_RENOVACION = "renovacion";
    private static final int LONGITUD_MINIMA_SECRETO = 32;
    private static final Base64.Encoder BASE64_URL = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder BASE64_URL_DECODER = Base64.getUrlDecoder();
    private static final String CABECERA = BASE64_URL.encodeToString(
            "{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));

    private final byte[] secreto;
    private final JsonMapper json = JsonMapper.builder().build();

    public record TokenEmitido(String token, Instant venceEn) {
    }

    public record TokenDeAcceso(long cuentaId, long sesionId, Rol rol, Instant venceEn) {
    }

    public record TokenDeRenovacion(long cuentaId, long sesionId, Instant venceEn) {
    }

    public TokensDeSesion(String secreto) {
        byte[] bytes = secreto == null ? new byte[0] : secreto.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < LONGITUD_MINIMA_SECRETO) {
            throw new IllegalArgumentException(
                    "El secreto de las sesiones debe tener al menos " + LONGITUD_MINIMA_SECRETO + " bytes.");
        }
        this.secreto = bytes;
    }

    public TokenEmitido emitirAcceso(long cuentaId, long sesionId, Rol rol, Instant ahora) {
        Instant venceEn = ReglasDeSesion.venceTokenDesde(ahora).truncatedTo(ChronoUnit.SECONDS);
        Map<String, Object> reclamos = new LinkedHashMap<>();
        reclamos.put("tipo", TIPO_ACCESO);
        reclamos.put("sub", Long.toString(cuentaId));
        reclamos.put("sid", sesionId);
        reclamos.put("rol", rol.name());
        reclamos.put("iat", ahora.getEpochSecond());
        reclamos.put("exp", venceEn.getEpochSecond());
        reclamos.put("jti", UUID.randomUUID().toString());
        return new TokenEmitido(firmar(reclamos), venceEn);
    }

    public TokenEmitido emitirRenovacion(long cuentaId, long sesionId, Instant ahora) {
        Instant venceEn = ReglasDeSesion.venceRenovacionDesde(ahora).truncatedTo(ChronoUnit.SECONDS);
        Map<String, Object> reclamos = new LinkedHashMap<>();
        reclamos.put("tipo", TIPO_RENOVACION);
        reclamos.put("sub", Long.toString(cuentaId));
        reclamos.put("sid", sesionId);
        reclamos.put("iat", ahora.getEpochSecond());
        reclamos.put("exp", venceEn.getEpochSecond());
        reclamos.put("jti", UUID.randomUUID().toString());
        return new TokenEmitido(firmar(reclamos), venceEn);
    }

    public TokenDeAcceso verificarAcceso(String token, Instant ahora) {
        JsonNode reclamos = verificar(token, ahora, TIPO_ACCESO);
        try {
            return new TokenDeAcceso(
                    Long.parseLong(reclamos.path("sub").asString("")),
                    reclamos.path("sid").asLong(0),
                    Rol.valueOf(reclamos.path("rol").asString("")),
                    Instant.ofEpochSecond(reclamos.path("exp").asLong(0)));
        } catch (RuntimeException error) {
            throw sinSesion();
        }
    }

    public TokenDeRenovacion verificarRenovacion(String token, Instant ahora) {
        JsonNode reclamos = verificar(token, ahora, TIPO_RENOVACION);
        try {
            return new TokenDeRenovacion(
                    Long.parseLong(reclamos.path("sub").asString("")),
                    reclamos.path("sid").asLong(0),
                    Instant.ofEpochSecond(reclamos.path("exp").asLong(0)));
        } catch (RuntimeException error) {
            throw sinSesion();
        }
    }

    public String huellaDeCodigo(String codigo) {
        return Huellas.hmacSha256Hex(secreto, "codigo:" + codigo);
    }

    public String huellaDeRenovacion(String token) {
        return Huellas.hmacSha256Hex(secreto, "renovacion:" + token);
    }

    private JsonNode verificar(String token, Instant ahora, String tipoEsperado) {
        try {
            if (token == null) {
                throw sinSesion();
            }
            String[] partes = token.split("\\.", -1);
            if (partes.length != 3 || partes[0].isEmpty() || partes[1].isEmpty() || partes[2].isEmpty()) {
                throw sinSesion();
            }
            byte[] firmaRecibida = BASE64_URL_DECODER.decode(partes[2]);
            byte[] firmaEsperada = Huellas.hmacSha256(
                    secreto, (partes[0] + "." + partes[1]).getBytes(StandardCharsets.US_ASCII));
            if (!MessageDigest.isEqual(firmaEsperada, firmaRecibida)) {
                throw sinSesion();
            }
            JsonNode cabecera = json.readTree(BASE64_URL_DECODER.decode(partes[0]));
            if (!ALGORITMO.equals(cabecera.path("alg").asString(""))) {
                throw sinSesion();
            }
            JsonNode reclamos = json.readTree(BASE64_URL_DECODER.decode(partes[1]));
            if (!tipoEsperado.equals(reclamos.path("tipo").asString(""))) {
                throw sinSesion();
            }
            if (reclamos.path("exp").asLong(0) <= ahora.getEpochSecond()) {
                throw sinSesion();
            }
            return reclamos;
        } catch (ErrorDeNegocio error) {
            throw error;
        } catch (RuntimeException error) {
            throw sinSesion();
        }
    }

    private String firmar(Map<String, Object> reclamos) {
        String cuerpo = BASE64_URL.encodeToString(json.writeValueAsBytes(reclamos));
        String contenido = CABECERA + "." + cuerpo;
        String firma = BASE64_URL.encodeToString(
                Huellas.hmacSha256(secreto, contenido.getBytes(StandardCharsets.US_ASCII)));
        return contenido + "." + firma;
    }

    private static ErrorDeNegocio sinSesion() {
        return new ErrorDeNegocio(CodigoDeError.SIN_SESION, "Inicia sesión para continuar.");
    }
}
