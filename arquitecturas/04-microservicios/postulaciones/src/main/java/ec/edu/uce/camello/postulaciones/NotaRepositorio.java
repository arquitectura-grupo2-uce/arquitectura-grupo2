package ec.edu.uce.camello.postulaciones;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import ec.edu.uce.camello.cuentas.Nota;
import ec.edu.uce.camello.cuentas.NotaDelNegocio;

/** Promedios del estudiante y del negocio. Una nota cuenta solo cuando los dos calificaron ese periodo. */
@Repository
public class NotaRepositorio {

    private static final String ES_VISIBLE = """
            EXISTS (
                SELECT 1 FROM calificacion otra
                WHERE otra.trabajo_id = c.trabajo_id
                  AND otra.periodo = c.periodo
                  AND otra.autor <> c.autor
            )
            """;

    private final JdbcTemplate jdbcTemplate;

    public NotaRepositorio(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Nota notaDelEstudiante(long estudianteId) {
        return jdbcTemplate.queryForObject("""
                SELECT round(avg(CAST(c.nota AS DECIMAL(10, 2))), 1) AS promedio, count(*) AS cantidad
                FROM calificacion c
                JOIN trabajo t ON t.id = c.trabajo_id
                JOIN postulacion p ON p.id = t.postulacion_id
                WHERE p.estudiante_id = ? AND c.autor = 'EMPLEADOR' AND
                """ + ES_VISIBLE, (fila, numero) -> new Nota(
                fila.getBigDecimal("promedio"), fila.getInt("cantidad")), estudianteId);
    }

    /** Promedio visible que los estudiantes dieron al negocio a través de sus trabajos. */
    public NotaDelNegocio notaDelNegocio(List<Long> ofertaIds) {
        if (ofertaIds.isEmpty()) {
            return new NotaDelNegocio(null, 0);
        }
        String marcadores = marcadores(ofertaIds.size());
        List<Object> argumentos = new ArrayList<>(ofertaIds);
        return jdbcTemplate.queryForObject("""
                SELECT round(avg(CAST(c.nota AS DECIMAL(10, 2))), 1) AS promedio, count(*) AS cantidad
                FROM calificacion c
                JOIN trabajo t ON t.id = c.trabajo_id
                JOIN postulacion p ON p.id = t.postulacion_id
                WHERE p.oferta_id IN (""" + marcadores + ") AND c.autor = 'ESTUDIANTE' AND "
                + ES_VISIBLE, (fila, numero) -> new NotaDelNegocio(
                fila.getBigDecimal("promedio"), fila.getInt("cantidad")),
                argumentos.toArray());
    }

    /** Estudiantes distintos con al menos un trabajo terminado en las ofertas del negocio. */
    public int estudiantesQueTrabajaron(List<Long> ofertaIds) {
        if (ofertaIds.isEmpty()) {
            return 0;
        }
        String marcadores = marcadores(ofertaIds.size());
        List<Object> argumentos = new ArrayList<>(ofertaIds);
        Integer total = jdbcTemplate.queryForObject("""
                SELECT count(DISTINCT p.estudiante_id)
                FROM trabajo t
                JOIN postulacion p ON p.id = t.postulacion_id
                WHERE p.oferta_id IN (""" + marcadores + ") AND t.estado = 'TERMINADO'",
                Integer.class, argumentos.toArray());
        return total == null ? 0 : total;
    }

    /** Oferta de cada trabajo terminado con su nota, del más nuevo al más antiguo. */
    public Map<Long, BigDecimal> notasPorOfertaTerminada(long estudianteId) {
        Map<Long, BigDecimal> notas = new LinkedHashMap<>();
        jdbcTemplate.query("""
                SELECT p.oferta_id, round(avg(CAST(c.nota AS DECIMAL(10, 2))), 1) AS nota
                FROM trabajo t
                JOIN postulacion p ON p.id = t.postulacion_id
                LEFT JOIN calificacion c ON c.trabajo_id = t.id AND c.autor = 'EMPLEADOR' AND
                """ + ES_VISIBLE + """
                WHERE p.estudiante_id = ? AND t.estado = 'TERMINADO'
                GROUP BY t.id, p.oferta_id
                ORDER BY t.terminado_en DESC, t.id DESC
                """, fila -> {
            notas.put(fila.getLong("oferta_id"), fila.getBigDecimal("nota"));
        }, estudianteId);
        return notas;
    }

    private static String marcadores(int cantidad) {
        return java.util.stream.IntStream.range(0, cantidad)
                .mapToObj(numero -> "?")
                .collect(Collectors.joining(", "));
    }
}
