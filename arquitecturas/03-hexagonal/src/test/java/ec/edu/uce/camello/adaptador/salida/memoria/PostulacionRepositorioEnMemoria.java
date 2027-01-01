package ec.edu.uce.camello.adaptador.salida.memoria;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.PostulacionRepositorio;
import ec.edu.uce.camello.dominio.emparejamiento.Afinidad;
import ec.edu.uce.camello.dominio.errores.CodigoDeError;
import ec.edu.uce.camello.dominio.errores.ErrorDeNegocio;
import ec.edu.uce.camello.dominio.postulaciones.EstadoDePostulacion;
import ec.edu.uce.camello.dominio.postulaciones.Postulacion;

/** Cumple el mismo puerto que la versión de PostgreSQL, pero guarda todo en una lista. */
public class PostulacionRepositorioEnMemoria implements PostulacionRepositorio {

    private final List<Postulacion> guardadas = new ArrayList<>();
    private final Clock reloj;
    private long ultimoId;

    public PostulacionRepositorioEnMemoria(Clock reloj) {
        this.reloj = reloj;
    }

    @Override
    public long crear(long ofertaId, long estudianteId, Afinidad afinidad) {
        if (yaPostulo(ofertaId, estudianteId)) {
            throw new ErrorDeNegocio(CodigoDeError.YA_POSTULASTE, "Ya postulaste a este trabajo.");
        }
        guardadas.add(new Postulacion(
                ++ultimoId, ofertaId, estudianteId, EstadoDePostulacion.ENVIADA, afinidad, reloj.instant()));
        return ultimoId;
    }

    @Override
    public boolean yaPostulo(long ofertaId, long estudianteId) {
        return guardadas.stream().anyMatch(postulacion ->
                postulacion.ofertaId() == ofertaId && postulacion.estudianteId() == estudianteId);
    }

    @Override
    public Optional<Postulacion> buscarPorId(long postulacionId) {
        return guardadas.stream().filter(postulacion -> postulacion.id() == postulacionId).findFirst();
    }

    @Override
    public List<Postulacion> enviadasPor(long estudianteId) {
        return guardadas.stream()
                .filter(postulacion -> postulacion.estudianteId() == estudianteId)
                .sorted(Comparator.comparing(Postulacion::enviadaEn).thenComparing(Postulacion::id).reversed())
                .toList();
    }

    @Override
    public List<Postulacion> recibidasEn(long ofertaId) {
        Comparator<Postulacion> porAfinidad = Comparator.comparing(
                postulacion -> postulacion.afinidad().total(), Comparator.reverseOrder());
        return guardadas.stream()
                .filter(postulacion -> postulacion.ofertaId() == ofertaId)
                .sorted(porAfinidad.thenComparing(Postulacion::id))
                .toList();
    }

    @Override
    public void cambiarEstado(long postulacionId, EstadoDePostulacion estado) {
        guardadas.replaceAll(postulacion -> postulacion.id() != postulacionId ? postulacion : new Postulacion(
                postulacion.id(), postulacion.ofertaId(), postulacion.estudianteId(), estado,
                postulacion.afinidad(), postulacion.enviadaEn()));
    }
}
