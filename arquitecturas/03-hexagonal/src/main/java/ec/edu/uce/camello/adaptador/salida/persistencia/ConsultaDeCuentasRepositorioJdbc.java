package ec.edu.uce.camello.adaptador.salida.persistencia;

import java.time.LocalTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import ec.edu.uce.camello.cuentas.ConsultaDeCuentasRepositorio;
import ec.edu.uce.camello.cuentas.DatosDelLocal;
import ec.edu.uce.camello.dominio.cuentas.ClaseDelEstudiante;
import ec.edu.uce.camello.dominio.cuentas.DatosDelPostulante;
import ec.edu.uce.camello.dominio.cuentas.PerfilDelEstudiante;
import ec.edu.uce.camello.dominio.cuentas.Rol;

@Repository
public class ConsultaDeCuentasRepositorioJdbc implements ConsultaDeCuentasRepositorio {

    private final JdbcTemplate jdbcTemplate;

    public ConsultaDeCuentasRepositorioJdbc(@Qualifier("jdbcCuentas") JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Optional<PerfilDelEstudiante> buscarPerfil(long estudianteId) {
        return jdbcTemplate.query("""
                SELECT carrera, sector
                FROM estudiante
                WHERE cuenta_id = ? AND carrera IS NOT NULL
                """, (fila, numero) -> new PerfilDelEstudiante(
                fila.getString("carrera"),
                fila.getString("sector"),
                habilidadesDe(estudianteId),
                clasesDe(estudianteId),
                vecesPorGustoDe(estudianteId)), estudianteId).stream().findFirst();
    }

    @Override
    public Optional<DatosDelPostulante> buscarPostulante(long estudianteId) {
        return jdbcTemplate.query("""
                SELECT c.id, c.nombre, c.foto_url, e.carrera, e.semestre
                FROM cuenta c
                JOIN estudiante e ON e.cuenta_id = c.id
                WHERE c.id = ? AND e.carrera IS NOT NULL
                """, (fila, numero) -> new DatosDelPostulante(
                fila.getLong("id"),
                fila.getString("nombre"),
                fila.getString("carrera"),
                fila.getInt("semestre"),
                fila.getString("foto_url"),
                habilidadesDe(estudianteId)), estudianteId).stream().findFirst();
    }

    @Override
    public Optional<DatosDelLocal> buscarLocal(long negocioId) {
        return jdbcTemplate.query("""
                SELECT nombre, barrio
                FROM negocio
                WHERE cuenta_id = ? AND nombre IS NOT NULL
                """, (fila, numero) -> new DatosDelLocal(
                fila.getString("nombre"),
                fila.getString("barrio")), negocioId).stream().findFirst();
    }

    @Override
    public Map<Long, DatosDelLocal> buscarLocales(Collection<Long> negocioIds) {
        if (negocioIds == null || negocioIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, DatosDelLocal> locales = new HashMap<>();
        jdbcTemplate.query("""
                SELECT cuenta_id, nombre, barrio
                FROM negocio
                WHERE cuenta_id = ANY (?) AND nombre IS NOT NULL
                """, fila -> {
            locales.put(fila.getLong("cuenta_id"), new DatosDelLocal(
                    fila.getString("nombre"),
                    fila.getString("barrio")));
        }, (Object) negocioIds.stream().distinct().toArray(Long[]::new));
        return locales;
    }

    @Override
    public Optional<String> buscarDireccion(long negocioId) {
        return jdbcTemplate.queryForList("""
                SELECT direccion
                FROM negocio
                WHERE cuenta_id = ? AND direccion IS NOT NULL
                """, String.class, negocioId).stream().findFirst();
    }

    @Override
    public Optional<Rol> buscarRol(long cuentaId) {
        return jdbcTemplate.queryForList("SELECT rol FROM cuenta WHERE id = ?", String.class, cuentaId)
                .stream().findFirst().map(Rol::valueOf);
    }

    private List<String> habilidadesDe(long estudianteId) {
        return jdbcTemplate.queryForList("""
                SELECT habilidad
                FROM estudiante_habilidad
                WHERE estudiante_id = ?
                ORDER BY orden
                """, String.class, estudianteId);
    }

    private List<ClaseDelEstudiante> clasesDe(long estudianteId) {
        return jdbcTemplate.query("""
                SELECT dia, desde, hasta, materia
                FROM clase
                WHERE estudiante_id = ?
                """, (fila, numero) -> new ClaseDelEstudiante(
                fila.getString("dia"),
                fila.getObject("desde", LocalTime.class),
                fila.getObject("hasta", LocalTime.class),
                fila.getString("materia")), estudianteId);
    }

    private Map<String, Integer> vecesPorGustoDe(long estudianteId) {
        Map<String, Integer> veces = new HashMap<>();
        jdbcTemplate.query("""
                SELECT gusto, count(*) AS veces
                FROM eleccion
                WHERE estudiante_id = ?
                GROUP BY gusto
                """, fila -> {
            veces.put(fila.getString("gusto"), fila.getInt("veces"));
        }, estudianteId);
        return veces;
    }
}
