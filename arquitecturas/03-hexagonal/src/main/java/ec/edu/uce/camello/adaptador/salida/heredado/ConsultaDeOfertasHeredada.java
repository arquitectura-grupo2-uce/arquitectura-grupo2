package ec.edu.uce.camello.adaptador.salida.heredado;

import java.util.List;

import org.springframework.stereotype.Component;

import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.ConsultaDeOfertas;
import ec.edu.uce.camello.dominio.ofertas.Oferta;
import ec.edu.uce.camello.ofertas.OfertaServicio;

/** Adaptador temporal hasta CAM-51 para consultar ofertas desde el paquete heredado. */
@Component
public class ConsultaDeOfertasHeredada implements ConsultaDeOfertas {

    private final OfertaServicio ofertas;

    public ConsultaDeOfertasHeredada(OfertaServicio ofertas) {
        this.ofertas = ofertas;
    }

    @Override
    public List<Oferta> consultarPublicadas() {
        return ofertas.consultarPublicadas();
    }

    @Override
    public Oferta buscarOferta(long ofertaId) {
        return ofertas.buscarOferta(ofertaId);
    }
}
