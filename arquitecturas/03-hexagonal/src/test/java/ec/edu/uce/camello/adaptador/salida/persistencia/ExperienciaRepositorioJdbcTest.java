package ec.edu.uce.camello.adaptador.salida.persistencia;

import org.springframework.beans.factory.annotation.Autowired;

import ec.edu.uce.camello.adaptador.salida.ContratoDeExperienciaRepositorio;
import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.ExperienciaRepositorio;
import ec.edu.uce.pruebas.PruebaConDatos;

class ExperienciaRepositorioJdbcTest extends PruebaConDatos implements ContratoDeExperienciaRepositorio {

    @Autowired
    private ExperienciaRepositorio repositorio;

    @Override
    public ExperienciaRepositorio repositorio() {
        return repositorio;
    }
}
