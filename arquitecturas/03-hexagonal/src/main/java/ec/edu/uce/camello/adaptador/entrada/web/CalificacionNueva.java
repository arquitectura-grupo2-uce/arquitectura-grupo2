package ec.edu.uce.camello.adaptador.entrada.web;

import java.util.List;

import ec.edu.uce.camello.dominio.postulaciones.Etiqueta;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CalificacionNueva(
        @NotNull(message = "Elige una nota")
        @Min(value = 1, message = "La nota va de 1 a 5")
        @Max(value = 5, message = "La nota va de 1 a 5") Integer nota,
        List<@NotNull(message = "Elige una etiqueta válida") Etiqueta> etiquetas,
        @Size(max = 300, message = "Escribe hasta 300 letras") String comentario) {

    public CalificacionNueva {
        etiquetas = etiquetas == null ? List.of() : etiquetas;
        comentario = comentario == null || comentario.isBlank() ? null : comentario.strip();
    }
}
