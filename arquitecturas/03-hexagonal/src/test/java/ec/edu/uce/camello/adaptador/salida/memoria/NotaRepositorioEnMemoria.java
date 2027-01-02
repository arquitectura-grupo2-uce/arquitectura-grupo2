package ec.edu.uce.camello.adaptador.salida.memoria;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.NotaRepositorio;
import ec.edu.uce.camello.dominio.cuentas.Nota;
import ec.edu.uce.camello.dominio.cuentas.NotaDelNegocio;
import ec.edu.uce.camello.dominio.cuentas.Rol;
import ec.edu.uce.camello.dominio.postulaciones.CalificacionGuardada;
import ec.edu.uce.camello.dominio.postulaciones.EstadoDeTrabajo;
import ec.edu.uce.camello.dominio.postulaciones.TrabajoGuardado;

public class NotaRepositorioEnMemoria implements NotaRepositorio {

    private final TrabajoRepositorioEnMemoria trabajos;
    private final CalificacionRepositorioEnMemoria calificaciones;

    public NotaRepositorioEnMemoria(
            TrabajoRepositorioEnMemoria trabajos, CalificacionRepositorioEnMemoria calificaciones) {
        this.trabajos = trabajos;
        this.calificaciones = calificaciones;
    }

    @Override
    public Nota notaDelEstudiante(long estudianteId) {
        List<CalificacionGuardada> visibles = calificaciones.visiblesDelEstudiante(estudianteId);
        return new Nota(promedioDe(visibles), visibles.size());
    }

    @Override
    public NotaDelNegocio notaDelNegocio(List<Long> ofertaIds) {
        List<CalificacionGuardada> visibles = calificaciones.visiblesDeLasOfertas(ofertaIds);
        return new NotaDelNegocio(promedioDe(visibles), visibles.size());
    }

    @Override
    public int estudiantesQueTrabajaron(List<Long> ofertaIds) {
        return (int) trabajos.deLasOfertas(ofertaIds).stream()
                .filter(trabajo -> trabajo.estado() == EstadoDeTrabajo.TERMINADO)
                .map(TrabajoGuardado::estudianteId)
                .distinct()
                .count();
    }

    @Override
    public Map<Long, BigDecimal> notasPorOfertaTerminada(long estudianteId) {
        Map<Long, BigDecimal> notas = new LinkedHashMap<>();
        trabajos.delEstudiante(estudianteId).stream()
                .filter(trabajo -> trabajo.estado() == EstadoDeTrabajo.TERMINADO)
                .sorted(Comparator.comparing(TrabajoGuardado::terminadoEn).reversed())
                .forEach(trabajo -> {
                    // No sirve putIfAbsent: si el más nuevo aún no tiene nota, tomaría la de uno anterior.
                    if (!notas.containsKey(trabajo.ofertaId())) {
                        notas.put(trabajo.ofertaId(), promedioDe(
                                calificaciones.visiblesDelTrabajo(trabajo.id(), Rol.EMPLEADOR)));
                    }
                });
        return notas;
    }

    /** Un decimal, como el promedio de PostgreSQL. Sin notas no hay promedio. */
    private static BigDecimal promedioDe(List<CalificacionGuardada> visibles) {
        if (visibles.isEmpty()) {
            return null;
        }
        int suma = visibles.stream().mapToInt(CalificacionGuardada::nota).sum();
        return BigDecimal.valueOf(suma).divide(BigDecimal.valueOf(visibles.size()), 1, RoundingMode.HALF_UP);
    }
}
