package ec.edu.uce.camello.adaptador.salida.persistencia;

import org.springframework.beans.factory.annotation.Autowired;

import ec.edu.uce.camello.adaptador.salida.ContratoDeGuardadosRepositorio;
import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.GuardadosRepositorio;
import ec.edu.uce.pruebas.PruebaConDatos;

class GuardadosRepositorioJdbcTest extends PruebaConDatos implements ContratoDeGuardadosRepositorio {

    @Autowired
    private GuardadosRepositorio repositorio;

    @Override
    public GuardadosRepositorio repositorio() {
        return repositorio;
    }
}
