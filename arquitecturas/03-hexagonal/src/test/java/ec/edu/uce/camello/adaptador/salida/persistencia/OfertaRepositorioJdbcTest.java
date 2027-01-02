package ec.edu.uce.camello.adaptador.salida.persistencia;

import org.springframework.beans.factory.annotation.Autowired;

import ec.edu.uce.camello.adaptador.salida.ContratoDeOfertaRepositorio;
import ec.edu.uce.camello.ofertas.OfertaRepositorio;
import ec.edu.uce.pruebas.PruebaConDatos;

class OfertaRepositorioJdbcTest extends PruebaConDatos implements ContratoDeOfertaRepositorio {

    @Autowired
    private OfertaRepositorio repositorio;

    @Override
    public OfertaRepositorio repositorio() {
        return repositorio;
    }

    @Override
    public long crearNegocio() {
        return crearNegocio("Librería de Prueba", "La Gasca");
    }
}
