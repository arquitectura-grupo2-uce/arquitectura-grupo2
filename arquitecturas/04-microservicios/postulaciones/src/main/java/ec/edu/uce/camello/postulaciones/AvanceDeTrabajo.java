package ec.edu.uce.camello.postulaciones;

import jakarta.validation.constraints.NotNull;

public record AvanceDeTrabajo(@NotNull(message = "Elige un estado") EstadoDeTrabajo estado) {
}
