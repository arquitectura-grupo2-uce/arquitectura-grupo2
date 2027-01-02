package ec.edu.uce.camello.ofertas;

import java.math.BigDecimal;
import java.util.List;

/** Datos que el empleador envía para publicar una oferta, antes de validarlos. */
public record OfertaNueva(
        String titulo,
        String descripcion,
        List<String> tareas,
        String categoria,
        List<String> habilidades,
        TurnoNuevo turno,
        BigDecimal pagoPorDia,
        String formaDePago) {
}
