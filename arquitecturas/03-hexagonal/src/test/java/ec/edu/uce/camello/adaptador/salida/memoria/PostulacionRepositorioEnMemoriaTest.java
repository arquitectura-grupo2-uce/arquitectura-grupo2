package ec.edu.uce.camello.adaptador.salida.memoria;

import java.time.Clock;

import ec.edu.uce.camello.adaptador.salida.ContratoDePostulacionRepositorio;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.PostulacionRepositorio;

class PostulacionRepositorioEnMemoriaTest implements ContratoDePostulacionRepositorio {

    private final PostulacionRepositorio repositorio =
            new PostulacionRepositorioEnMemoria(Clock.systemUTC());
    private long ultimoId;

    @Override
    public PostulacionRepositorio repositorio() {
        return repositorio;
    }

    @Override
    public long crearEstudiante() {
        return ++ultimoId;
    }

    @Override
    public long crearOferta() {
        return ++ultimoId;
    }
}
