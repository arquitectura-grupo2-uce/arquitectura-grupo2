package ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida;

import java.util.Set;

public interface GuardadosRepositorio {

    void guardar(long estudianteId, long ofertaId);

    void quitar(long estudianteId, long ofertaId);

    Set<Long> guardadasPor(long estudianteId);
}
