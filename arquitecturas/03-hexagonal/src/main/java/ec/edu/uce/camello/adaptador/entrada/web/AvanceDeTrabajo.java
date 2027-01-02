package ec.edu.uce.camello.adaptador.entrada.web;

import ec.edu.uce.camello.dominio.postulaciones.EstadoDeTrabajo;
import jakarta.validation.constraints.NotNull;

public record AvanceDeTrabajo(@NotNull(message = "Elige un estado") EstadoDeTrabajo estado) {
}
