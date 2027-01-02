package ec.edu.uce.camello.adaptador.salida.memoria;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.ConsultaDeOfertas;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.GestionDeOfertas;
import ec.edu.uce.camello.dominio.errores.CodigoDeError;
import ec.edu.uce.camello.dominio.errores.ErrorDeNegocio;
import ec.edu.uce.camello.dominio.ofertas.Oferta;

/** Una sola lista de ofertas cumple los dos puertos: el de Emparejamiento y el de Postulaciones. */
public class OfertasEnMemoria implements ConsultaDeOfertas, GestionDeOfertas {

    private final Map<Long, Oferta> guardadas = new LinkedHashMap<>();

    public void publicar(Oferta oferta) {
        guardadas.put(oferta.id(), oferta);
    }

    @Override
    public List<Oferta> consultarPublicadas() {
        return guardadas.values().stream().filter(oferta -> !oferta.estaCerrada()).toList();
    }

    @Override
    public Oferta buscarOferta(long ofertaId) {
        Oferta oferta = guardadas.get(ofertaId);
        if (oferta == null) {
            throw new ErrorDeNegocio(CodigoDeError.NO_EXISTE, "No encontramos lo que buscas.");
        }
        return oferta;
    }

    @Override
    public Oferta buscarOfertaParaCambiar(long ofertaId) {
        return buscarOferta(ofertaId);
    }

    @Override
    public Map<Long, Oferta> buscarOfertas(Collection<Long> ofertaIds) {
        return ofertaIds.stream().distinct().collect(Collectors.toMap(Function.identity(), this::buscarOferta));
    }

    @Override
    public List<Long> idsDelNegocio(long negocioId) {
        return guardadas.values().stream()
                .filter(oferta -> oferta.negocioId() == negocioId)
                .map(Oferta::id)
                .toList();
    }

    @Override
    public void cerrarOferta(long ofertaId) {
        cambiarEstado(ofertaId, Oferta.CERRADA);
    }

    @Override
    public void reabrirOferta(long ofertaId) {
        cambiarEstado(ofertaId, Oferta.PUBLICADA);
    }

    private void cambiarEstado(long ofertaId, String estado) {
        Oferta oferta = buscarOferta(ofertaId);
        guardadas.put(ofertaId, new Oferta(
                oferta.id(), estado, oferta.negocioId(), oferta.nombreNegocio(), oferta.barrio(),
                oferta.titulo(), oferta.descripcion(), oferta.tareas(), oferta.categoria(),
                oferta.habilidades(), oferta.turno(), oferta.pagoPorDia(), oferta.pagoMensualEstimado(),
                oferta.formaDePago(), oferta.fotoUrl(), oferta.publicadaEn()));
    }
}
