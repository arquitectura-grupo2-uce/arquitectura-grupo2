package ec.edu.uce.camello.adaptador.salida.heredado;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.GestionDeOfertas;
import ec.edu.uce.camello.dominio.ofertas.Oferta;
import ec.edu.uce.camello.ofertas.OfertaServicio;

/** Adaptador temporal hasta CAM-51 para gestionar ofertas desde el paquete heredado. */
@Component
public class GestionDeOfertasHeredada implements GestionDeOfertas {

    private final OfertaServicio ofertas;

    public GestionDeOfertasHeredada(OfertaServicio ofertas) {
        this.ofertas = ofertas;
    }

    @Override
    public Oferta buscarOferta(long ofertaId) {
        return ofertas.buscarOferta(ofertaId);
    }

    @Override
    public Oferta buscarOfertaParaCambiar(long ofertaId) {
        return ofertas.buscarOfertaParaCambiar(ofertaId);
    }

    @Override
    public Map<Long, Oferta> buscarOfertas(Collection<Long> ofertaIds) {
        return ofertas.buscarOfertas(ofertaIds);
    }

    @Override
    public List<Long> idsDelNegocio(long negocioId) {
        return ofertas.idsDelNegocio(negocioId);
    }

    @Override
    public void cerrarOferta(long ofertaId) {
        ofertas.cerrarOferta(ofertaId);
    }

    @Override
    public void reabrirOferta(long ofertaId) {
        ofertas.reabrirOferta(ofertaId);
    }
}
