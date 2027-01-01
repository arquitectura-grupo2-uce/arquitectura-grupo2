package ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida;

import java.util.List;
import java.util.Optional;

import ec.edu.uce.camello.dominio.emparejamiento.Afinidad;
import ec.edu.uce.camello.dominio.postulaciones.EstadoDePostulacion;
import ec.edu.uce.camello.dominio.postulaciones.Postulacion;

public interface PostulacionRepositorio {

    long crear(long ofertaId, long estudianteId, Afinidad afinidad);

    boolean yaPostulo(long ofertaId, long estudianteId);

    boolean tieneAceptada(long ofertaId);

    Optional<Postulacion> buscarPorId(long postulacionId);

    List<Postulacion> enviadasPor(long estudianteId);

    List<Postulacion> recibidasEn(long ofertaId);

    void cambiarEstado(long postulacionId, EstadoDePostulacion estado);
}
