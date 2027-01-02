package ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida;

import java.time.Instant;
import java.util.List;

import ec.edu.uce.camello.dominio.cuentas.Rol;
import ec.edu.uce.camello.dominio.postulaciones.CalificacionGuardada;
import ec.edu.uce.camello.dominio.postulaciones.Etiqueta;

public interface CalificacionRepositorio {

    void crear(
            long trabajoId,
            Rol autor,
            String periodo,
            int nota,
            List<Etiqueta> etiquetas,
            String comentario,
            Instant ahora);

    boolean yaCalifico(long trabajoId, Rol autor, String periodo);

    List<CalificacionGuardada> delTrabajo(long trabajoId);

    List<CalificacionGuardada> visiblesDelEstudiante(long estudianteId);

    List<CalificacionGuardada> visiblesDeLasOfertas(List<Long> ofertaIds);
}
