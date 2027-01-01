package ec.edu.uce.camello.adaptador.salida.memoria;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.GuardadosRepositorio;

public class GuardadosRepositorioEnMemoria implements GuardadosRepositorio {

    private final Map<Long, Set<Long>> guardadas = new HashMap<>();

    @Override
    public void guardar(long estudianteId, long ofertaId) {
        guardadas.computeIfAbsent(estudianteId, id -> new HashSet<>()).add(ofertaId);
    }

    @Override
    public void quitar(long estudianteId, long ofertaId) {
        guardadas.getOrDefault(estudianteId, new HashSet<>()).remove(ofertaId);
    }

    @Override
    public Set<Long> guardadasPor(long estudianteId) {
        return Set.copyOf(guardadas.getOrDefault(estudianteId, Set.of()));
    }
}
