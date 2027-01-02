package ec.edu.uce.camello.adaptador.salida.persistencia;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import ec.edu.uce.camello.catalogos.CatalogoRepositorio;
import ec.edu.uce.camello.dominio.catalogos.Catalogos;

@Repository
public class CatalogoRepositorioJdbc implements CatalogoRepositorio {

    private final JdbcTemplate jdbcTemplate;

    public CatalogoRepositorioJdbc(@Qualifier("jdbcCuentas") JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<Catalogos.Carrera> consultarCarreras() {
        Map<String, List<String>> habilidadesPorCarrera = new LinkedHashMap<>();
        jdbcTemplate.query("""
                SELECT c.nombre AS carrera, ch.habilidad_nombre AS habilidad
                FROM carrera c
                LEFT JOIN carrera_habilidad ch ON ch.carrera_nombre = c.nombre
                ORDER BY c.orden, ch.orden
                """, fila -> {
            List<String> habilidades = habilidadesPorCarrera.computeIfAbsent(
                    fila.getString("carrera"), nombre -> new ArrayList<>());
            String habilidad = fila.getString("habilidad");
            if (habilidad != null) {
                habilidades.add(habilidad);
            }
        });
        return habilidadesPorCarrera.entrySet().stream()
                .map(entrada -> new Catalogos.Carrera(entrada.getKey(), List.copyOf(entrada.getValue())))
                .toList();
    }

    @Override
    public List<Catalogos.Categoria> consultarCategorias() {
        return jdbcTemplate.query("""
                SELECT codigo, nombre, gusto
                FROM categoria
                ORDER BY orden
                """, (fila, numero) -> new Catalogos.Categoria(
                fila.getString("codigo"),
                fila.getString("nombre"),
                fila.getString("gusto")));
    }

    @Override
    public List<Catalogos.Barrio> consultarBarrios() {
        return jdbcTemplate.query("""
                SELECT nombre, latitud, longitud, km_desde_uce
                FROM barrio
                ORDER BY orden
                """, (fila, numero) -> new Catalogos.Barrio(
                fila.getString("nombre"),
                fila.getDouble("latitud"),
                fila.getDouble("longitud"),
                fila.getDouble("km_desde_uce")));
    }

    @Override
    public List<String> consultarTiposDeNegocio() {
        return jdbcTemplate.queryForList("""
                SELECT nombre
                FROM tipo_negocio
                ORDER BY orden
                """, String.class);
    }

    @Override
    public List<Catalogos.Gusto> consultarGustos() {
        return jdbcTemplate.query("""
                SELECT codigo, apariciones_en_el_juego
                FROM gusto
                ORDER BY orden
                """, (fila, numero) -> new Catalogos.Gusto(
                fila.getString("codigo"),
                fila.getInt("apariciones_en_el_juego")));
    }
}
