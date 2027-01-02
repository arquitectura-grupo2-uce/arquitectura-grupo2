package ec.edu.uce.camello.cuentas.dominio;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/** Reglas de duración, renovación de uso único y cierre de sesión. Sin Spring ni base de datos. */
public final class ReglasDeSesion {

    public static final Duration VIGENCIA_TOKEN = Duration.ofHours(1);
    public static final Duration VIGENCIA_RENOVACION = Duration.ofDays(30);
    public static final String PREFIJO_REVOCADA = "revocada:";

    private ReglasDeSesion() {
    }

    public enum ResultadoDeRenovacion {
        RENOVAR,
        CERRADA,
        VENCIDA,
        REVOCADA,
        REUTILIZADA
    }

    public record SesionGuardada(
            long id,
            long cuentaId,
            String tokenRenovacionHash,
            Instant creadaEn,
            Instant venceEn,
            Instant cerradaEn) {

        public boolean estaCerrada() {
            return cerradaEn != null;
        }
    }

    public static Instant venceTokenDesde(Instant ahora) {
        return ahora.plus(VIGENCIA_TOKEN);
    }

    public static Instant venceRenovacionDesde(Instant ahora) {
        return ahora.plus(VIGENCIA_RENOVACION);
    }

    /** El token de acceso deja de servir cuando la sesión se cierra por reutilización. */
    public static boolean sigueActiva(SesionGuardada sesion) {
        return !sesion.estaCerrada();
    }

    public static ResultadoDeRenovacion evaluarRenovacion(
            SesionGuardada sesion, String huellaPresentada, Instant ahora) {
        if (sesion.estaCerrada()) {
            return ResultadoDeRenovacion.CERRADA;
        }
        if (esRevocada(sesion.tokenRenovacionHash())) {
            return ResultadoDeRenovacion.REVOCADA;
        }
        if (!ahora.isBefore(sesion.venceEn())) {
            return ResultadoDeRenovacion.VENCIDA;
        }
        return Huellas.coinciden(sesion.tokenRenovacionHash(), huellaPresentada)
                ? ResultadoDeRenovacion.RENOVAR
                : ResultadoDeRenovacion.REUTILIZADA;
    }

    public static boolean esRevocada(String tokenRenovacionHash) {
        return tokenRenovacionHash != null && tokenRenovacionHash.startsWith(PREFIJO_REVOCADA);
    }

    /** Al salir se anula la renovación, pero el token de acceso actual sigue hasta vencer. */
    public static String marcadorDeRevocacion() {
        return PREFIJO_REVOCADA + UUID.randomUUID();
    }
}
