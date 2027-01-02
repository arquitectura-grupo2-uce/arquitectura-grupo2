package ec.edu.uce.camello.adaptador.salida.persistencia;

import org.springframework.beans.factory.annotation.Autowired;

import ec.edu.uce.camello.adaptador.salida.ContratoDeOcupacionRepositorio;
import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.OcupacionRepositorio;
import ec.edu.uce.pruebas.PruebaConDatos;

class OcupacionRepositorioJdbcTest extends PruebaConDatos implements ContratoDeOcupacionRepositorio {

    @Autowired
    private OcupacionRepositorio repositorio;

    @Override
    public OcupacionRepositorio repositorio() {
        return repositorio;
    }
}
