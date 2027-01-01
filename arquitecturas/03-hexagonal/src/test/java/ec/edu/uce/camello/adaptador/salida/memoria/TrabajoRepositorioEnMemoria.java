package ec.edu.uce.camello.adaptador.salida.memoria;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.OcupacionRepositorio;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.PostulacionRepositorio;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.TrabajoRepositorio;
import ec.edu.uce.camello.dominio.postulaciones.EstadoDeTrabajo;
import ec.edu.uce.camello.dominio.postulaciones.Postulacion;
import ec.edu.uce.camello.dominio.postulaciones.TrabajoGuardado;

public class TrabajoRepositorioEnMemoria implements TrabajoRepositorio {

    private record Fila(long postulacionId, TrabajoGuardado trabajo) {

        Fila con(EstadoDeTrabajo estado, Instant terminadoEn) {
            return new Fila(postulacionId, new TrabajoGuardado(
                    trabajo.id(), trabajo.ofertaId(), trabajo.estudianteId(), estado, terminadoEn));
        }
    }

    private final List<Fila> filas = new ArrayList<>();
    private final PostulacionRepositorio postulaciones;
    private final OcupacionRepositorio ocupaciones;
    private long ultimoId;

    public TrabajoRepositorioEnMemoria(PostulacionRepositorio postulaciones, OcupacionRepositorio ocupaciones) {
        this.postulaciones = postulaciones;
        this.ocupaciones = ocupaciones;
    }

    @Override
    public long crear(long postulacionId) {
        Postulacion postulacion = postulaciones.buscarPorId(postulacionId).orElseThrow();
        filas.add(new Fila(postulacionId, new TrabajoGuardado(
                ++ultimoId, postulacion.ofertaId(), postulacion.estudianteId(),
                EstadoDeTrabajo.POR_EMPEZAR, null)));
        return ultimoId;
    }

    @Override
    public Optional<TrabajoGuardado> buscarPorId(long trabajoId) {
        return buscar(trabajo -> trabajo.id() == trabajoId).stream().findFirst();
    }

    @Override
    public Optional<TrabajoGuardado> buscarParaCambiar(long trabajoId) {
        return buscarPorId(trabajoId);
    }

    @Override
    public List<TrabajoGuardado> delEstudiante(long estudianteId) {
        return buscar(trabajo -> trabajo.estudianteId() == estudianteId);
    }

    @Override
    public List<TrabajoGuardado> deLasOfertas(List<Long> ofertaIds) {
        return buscar(trabajo -> ofertaIds.contains(trabajo.ofertaId()));
    }

    @Override
    public void empezar(long trabajoId, Instant ahora) {
        cambiar(trabajoId, EstadoDeTrabajo.EN_CURSO, null);
    }

    @Override
    public void terminar(long trabajoId, Instant ahora) {
        cambiar(trabajoId, EstadoDeTrabajo.TERMINADO, ahora);
    }

    /** En PostgreSQL, el horario se borra en cascada con el trabajo. Aquí se hace a mano. */
    @Override
    public boolean borrarSinEmpezar(long postulacionId) {
        Optional<Fila> fila = filas.stream()
                .filter(una -> una.postulacionId() == postulacionId)
                .filter(una -> una.trabajo().estado() == EstadoDeTrabajo.POR_EMPEZAR)
                .findFirst();
        fila.ifPresent(una -> {
            filas.remove(una);
            ocupaciones.liberar(una.trabajo().id());
        });
        return fila.isPresent();
    }

    private List<TrabajoGuardado> buscar(Predicate<TrabajoGuardado> condicion) {
        return filas.stream()
                .map(Fila::trabajo)
                .filter(condicion)
                .sorted(Comparator.comparing(TrabajoGuardado::id).reversed())
                .toList();
    }

    private void cambiar(long trabajoId, EstadoDeTrabajo estado, Instant terminadoEn) {
        filas.replaceAll(fila -> fila.trabajo().id() == trabajoId ? fila.con(estado, terminadoEn) : fila);
    }
}
