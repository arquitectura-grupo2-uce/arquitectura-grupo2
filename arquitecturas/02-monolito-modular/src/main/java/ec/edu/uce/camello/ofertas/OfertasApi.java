package ec.edu.uce.camello.ofertas;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/** Interfaz pública del módulo Ofertas: lo que presta para que nadie más lea sus tablas. */
public interface OfertasApi {

    List<Oferta> consultarPublicadas();

    Oferta buscarOferta(long ofertaId);

    Map<Long, Oferta> buscarOfertas(Collection<Long> ofertaIds);

    List<Long> idsDelNegocio(long negocioId);

    /** Se usa dentro de una transacción: nadie más cambia la oferta hasta que termine. */
    Oferta buscarOfertaParaCambiar(long ofertaId);

    void cerrarOferta(long ofertaId);

    void reabrirOferta(long ofertaId);
}
