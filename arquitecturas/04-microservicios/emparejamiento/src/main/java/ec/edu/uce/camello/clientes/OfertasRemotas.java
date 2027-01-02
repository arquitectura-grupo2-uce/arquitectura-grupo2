package ec.edu.uce.camello.clientes;

import java.util.List;

import ec.edu.uce.camello.ofertas.Oferta;

/** Lo que Emparejamiento pide a Ofertas por HTTP. Nunca lee la base de Ofertas. */
public interface OfertasRemotas {

    List<Oferta> buscarPublicadas();

    Oferta buscarOferta(long ofertaId);
}
