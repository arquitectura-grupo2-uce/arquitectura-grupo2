package ec.edu.uce.camello.dominio.postulaciones;

import java.time.Instant;
import java.util.List;

/** El comentario es opcional: si no escribió uno, no se envía. */
public record Calificacion(
        int nota,
        List<Etiqueta> etiquetas,
        String comentario,
        String autor,
        String tituloDelTrabajo,
        Instant enviadaEn) {
}
