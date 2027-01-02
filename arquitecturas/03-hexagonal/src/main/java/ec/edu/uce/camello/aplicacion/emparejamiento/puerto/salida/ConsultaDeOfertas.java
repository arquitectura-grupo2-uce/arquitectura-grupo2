package ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida;

import java.util.List;

import ec.edu.uce.camello.dominio.ofertas.Oferta;

public interface ConsultaDeOfertas {

    List<Oferta> consultarPublicadas();

    Oferta buscarOferta(long ofertaId);
}
