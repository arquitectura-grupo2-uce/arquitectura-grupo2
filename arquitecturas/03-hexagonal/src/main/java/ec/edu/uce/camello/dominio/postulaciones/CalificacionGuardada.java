package ec.edu.uce.camello.dominio.postulaciones;

import java.time.Instant;
import java.util.List;

import ec.edu.uce.camello.dominio.cuentas.Rol;

public record CalificacionGuardada(
        long ofertaId,
        long estudianteId,
        Rol autor,
        String periodo,
        int nota,
        List<Etiqueta> etiquetas,
        String comentario,
        Instant enviadaEn) {
}
