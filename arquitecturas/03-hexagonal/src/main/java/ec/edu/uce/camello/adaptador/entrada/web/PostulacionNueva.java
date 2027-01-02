package ec.edu.uce.camello.adaptador.entrada.web;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record PostulacionNueva(
        @NotNull(message = "Elige una oferta")
        @Min(value = 1, message = "Elige una oferta válida") Long ofertaId) {
}
