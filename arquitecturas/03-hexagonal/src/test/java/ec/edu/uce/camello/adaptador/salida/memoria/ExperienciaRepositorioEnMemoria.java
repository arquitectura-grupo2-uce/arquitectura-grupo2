package ec.edu.uce.camello.adaptador.salida.memoria;

import java.util.HashMap;
import java.util.Map;

import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.ExperienciaRepositorio;

public class ExperienciaRepositorioEnMemoria implements ExperienciaRepositorio {

    private final Map<Long, Map<String, Integer>> terminados = new HashMap<>();

    @Override
    public Map<String, Integer> terminadosPorCategoria(long estudianteId) {
        return Map.copyOf(terminados.getOrDefault(estudianteId, Map.of()));
    }

    @Override
    public void sumarTerminado(long estudianteId, String categoria) {
        terminados.computeIfAbsent(estudianteId, id -> new HashMap<>()).merge(categoria, 1, Integer::sum);
    }
}
