package ec.edu.uce.camello.postulaciones;

import java.time.Instant;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

/** El comentario es opcional: si no escribió uno, no se envía. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record Calificacion(
        int nota,
        List<Etiqueta> etiquetas,
        String comentario,
        String autor,
        String tituloDelTrabajo,
        Instant enviadaEn) {
}
