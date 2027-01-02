package ec.edu.uce.camello.cuentas;

import java.math.BigDecimal;

/** Promedio visible de las calificaciones que recibió el negocio. */
public record NotaDelNegocio(BigDecimal promedio, int cantidad) {
}
