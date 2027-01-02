package ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida;

import java.util.Map;

public interface ExperienciaRepositorio {

    Map<String, Integer> terminadosPorCategoria(long estudianteId);

    void sumarTerminado(long estudianteId, long trabajoId, String categoria);
}
