package ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import ec.edu.uce.camello.dominio.postulaciones.TrabajoGuardado;

public interface TrabajoRepositorio {

    long crear(long postulacionId);

    Optional<TrabajoGuardado> buscarPorId(long trabajoId);

    Optional<TrabajoGuardado> buscarParaCambiar(long trabajoId);

    List<TrabajoGuardado> delEstudiante(long estudianteId);

    List<TrabajoGuardado> deLasOfertas(List<Long> ofertaIds);

    void empezar(long trabajoId, Instant ahora);

    void terminar(long trabajoId, Instant ahora);

    Optional<Long> borrarSinEmpezar(long postulacionId);
}
