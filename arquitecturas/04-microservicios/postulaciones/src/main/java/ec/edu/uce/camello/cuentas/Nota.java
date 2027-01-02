package ec.edu.uce.camello.cuentas;

import java.math.BigDecimal;

/** Promedio con un decimal y cuántas notas visibles lo forman. */
public record Nota(BigDecimal promedio, int cantidad) {
}
