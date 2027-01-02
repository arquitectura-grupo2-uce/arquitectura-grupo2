package ec.edu.uce.camello.clientes;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import ec.edu.uce.camello.ofertas.Oferta;

/** Lo que Postulaciones pide a Ofertas por HTTP. Nunca lee la base de Ofertas. */
public interface OfertasRemotas {

    /** Lanza NO_EXISTE si la oferta no existe. */
    Oferta buscarOferta(long ofertaId);

    /** Solo devuelve las ofertas que existen, indexadas por id. */
    Map<Long, Oferta> buscarOfertas(Collection<Long> ofertaIds);

    /** Todas las ofertas del negocio, publicadas o cerradas. */
    List<Long> idsDelNegocio(long negocioId);
}
