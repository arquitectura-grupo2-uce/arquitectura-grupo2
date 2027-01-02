package ec.edu.uce.camello.postulaciones;

import jakarta.validation.constraints.NotNull;

public record Decision(@NotNull(message = "Elige una decisión") EstadoDePostulacion estado) {
}
