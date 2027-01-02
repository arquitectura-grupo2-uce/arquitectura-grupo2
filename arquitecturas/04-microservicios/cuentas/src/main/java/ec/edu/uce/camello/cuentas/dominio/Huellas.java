package ec.edu.uce.camello.cuentas.dominio;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** Operaciones de huella usadas para no guardar códigos ni tokens en claro. */
public final class Huellas {

    private static final String ALGORITMO_HMAC = "HmacSHA256";

    private Huellas() {
    }

    public static byte[] hmacSha256(byte[] secreto, byte[] contenido) {
        try {
            Mac mac = Mac.getInstance(ALGORITMO_HMAC);
            mac.init(new SecretKeySpec(secreto, ALGORITMO_HMAC));
            return mac.doFinal(contenido);
        } catch (GeneralSecurityException error) {
            throw new IllegalStateException("No se pudo calcular la huella HMAC.", error);
        }
    }

    public static String hmacSha256Hex(byte[] secreto, String texto) {
        byte[] huella = hmacSha256(secreto, texto.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(huella);
    }

    public static boolean coinciden(String primera, String segunda) {
        if (primera == null || segunda == null) {
            return false;
        }
        return MessageDigest.isEqual(
                primera.getBytes(StandardCharsets.UTF_8),
                segunda.getBytes(StandardCharsets.UTF_8));
    }
}
