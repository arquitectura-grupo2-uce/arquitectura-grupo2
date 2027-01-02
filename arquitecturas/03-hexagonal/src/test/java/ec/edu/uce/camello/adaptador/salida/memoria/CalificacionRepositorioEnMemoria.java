package ec.edu.uce.camello.adaptador.salida.memoria;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.CalificacionRepositorio;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.TrabajoRepositorio;
import ec.edu.uce.camello.dominio.cuentas.Rol;
import ec.edu.uce.camello.dominio.errores.CodigoDeError;
import ec.edu.uce.camello.dominio.errores.ErrorDeNegocio;
import ec.edu.uce.camello.dominio.postulaciones.CalificacionGuardada;
import ec.edu.uce.camello.dominio.postulaciones.Etiqueta;
import ec.edu.uce.camello.dominio.postulaciones.TrabajoGuardado;

public class CalificacionRepositorioEnMemoria implements CalificacionRepositorio {

    private record Fila(long trabajoId, CalificacionGuardada calificacion) {
    }

    private final List<Fila> filas = new ArrayList<>();
    private final TrabajoRepositorio trabajos;

    public CalificacionRepositorioEnMemoria(TrabajoRepositorio trabajos) {
        this.trabajos = trabajos;
    }

    @Override
    public void crear(
            long trabajoId,
            Rol autor,
            String periodo,
            int nota,
            List<Etiqueta> etiquetas,
            String comentario,
            Instant ahora) {
        if (yaCalifico(trabajoId, autor, periodo)) {
            throw new ErrorDeNegocio(CodigoDeError.YA_CALIFICASTE, "Ya enviaste tu nota de este periodo.");
        }
        TrabajoGuardado trabajo = trabajos.buscarPorId(trabajoId).orElseThrow();
        filas.add(new Fila(trabajoId, new CalificacionGuardada(
                trabajo.ofertaId(), trabajo.estudianteId(), autor, periodo, nota,
                etiquetas.stream().sorted().toList(), comentario, ahora)));
    }

    @Override
    public boolean yaCalifico(long trabajoId, Rol autor, String periodo) {
        return filas.stream().anyMatch(fila -> fila.trabajoId() == trabajoId
                && fila.calificacion().autor() == autor
                && fila.calificacion().periodo().equals(periodo));
    }

    @Override
    public List<CalificacionGuardada> delTrabajo(long trabajoId) {
        return filas.stream()
                .filter(fila -> fila.trabajoId() == trabajoId)
                .map(Fila::calificacion)
                .sorted(Comparator.comparing(CalificacionGuardada::periodo).reversed())
                .toList();
    }

    @Override
    public List<CalificacionGuardada> visiblesDelEstudiante(long estudianteId) {
        return visibles(Rol.EMPLEADOR, calificacion -> calificacion.estudianteId() == estudianteId);
    }

    @Override
    public List<CalificacionGuardada> visiblesDeLasOfertas(List<Long> ofertaIds) {
        return visibles(Rol.ESTUDIANTE, calificacion -> ofertaIds.contains(calificacion.ofertaId()));
    }

    List<CalificacionGuardada> visiblesDelTrabajo(long trabajoId, Rol autor) {
        return filas.stream()
                .filter(fila -> fila.trabajoId() == trabajoId)
                .filter(fila -> fila.calificacion().autor() == autor)
                .filter(this::yaCalificaronLosDos)
                .map(Fila::calificacion)
                .toList();
    }

    private List<CalificacionGuardada> visibles(Rol autor, Predicate<CalificacionGuardada> condicion) {
        return filas.reversed().stream()
                .filter(fila -> fila.calificacion().autor() == autor)
                .filter(fila -> condicion.test(fila.calificacion()))
                .filter(this::yaCalificaronLosDos)
                .map(Fila::calificacion)
                .sorted(Comparator.comparing(CalificacionGuardada::enviadaEn).reversed())
                .toList();
    }

    private boolean yaCalificaronLosDos(Fila fila) {
        Rol otro = fila.calificacion().autor() == Rol.ESTUDIANTE ? Rol.EMPLEADOR : Rol.ESTUDIANTE;
        return yaCalifico(fila.trabajoId(), otro, fila.calificacion().periodo());
    }
}
