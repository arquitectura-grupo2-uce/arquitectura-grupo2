package ec.edu.uce.camello.cuentas.dominio;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.regex.Pattern;

/** Reglas de los códigos de 4 números que llegan al correo. Sin Spring ni base de datos. */
public final class ReglasDeCodigo {

    public static final int DIGITOS = 4;
    public static final Duration VIGENCIA = Duration.ofMinutes(10);
    public static final int MAX_INTENTOS_FALLIDOS = 5;

    private static final Pattern FORMATO = Pattern.compile("\\d{4}");
    private static final int CANTIDAD_DE_CODIGOS = 10_000;

    private ReglasDeCodigo() {
    }

    public enum EstadoDeCodigo {
        SIRVE,
        INCORRECTO,
        VENCIDO,
        USADO,
        ANULADO
    }

    public record CodigoGuardado(
            long id,
            long cuentaId,
            String codigoHash,
            Instant creadoEn,
            Instant venceEn,
            int intentosFallidos,
            Instant usadoEn) {
    }

    public static String generar(java.util.random.RandomGenerator azar) {
        return String.format(Locale.ROOT, "%0" + DIGITOS + "d", azar.nextInt(CANTIDAD_DE_CODIGOS));
    }

    public static boolean tieneFormatoValido(String codigo) {
        return codigo != null && FORMATO.matcher(codigo).matches();
    }

    public static Instant venceDesde(Instant creadoEn) {
        return creadoEn.plus(VIGENCIA);
    }

    public static EstadoDeCodigo evaluar(
            CodigoGuardado codigo, String huellaPresentada, Instant ahora) {
        if (codigo.usadoEn() != null) {
            return EstadoDeCodigo.USADO;
        }
        if (!ahora.isBefore(codigo.venceEn())) {
            return EstadoDeCodigo.VENCIDO;
        }
        if (codigo.intentosFallidos() >= MAX_INTENTOS_FALLIDOS) {
            return EstadoDeCodigo.ANULADO;
        }
        return Huellas.coinciden(codigo.codigoHash(), huellaPresentada)
                ? EstadoDeCodigo.SIRVE
                : EstadoDeCodigo.INCORRECTO;
    }
}
