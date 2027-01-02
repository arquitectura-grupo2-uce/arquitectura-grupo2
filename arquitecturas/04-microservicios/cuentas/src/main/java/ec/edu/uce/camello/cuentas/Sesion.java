package ec.edu.uce.camello.cuentas;

import java.time.Instant;

public record Sesion(
        String token,
        Instant venceEn,
        String tokenDeRenovacion,
        Cuenta cuenta,
        boolean perfilCompleto) {
}
