package ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import ec.edu.uce.camello.dominio.ofertas.Oferta;

public interface GestionDeOfertas {

    Oferta buscarOferta(long ofertaId);

    Oferta buscarOfertaParaCambiar(long ofertaId);

    Map<Long, Oferta> buscarOfertas(Collection<Long> ofertaIds);

    List<Long> idsDelNegocio(long negocioId);

    void cerrarOferta(long ofertaId);

    void reabrirOferta(long ofertaId);
}
