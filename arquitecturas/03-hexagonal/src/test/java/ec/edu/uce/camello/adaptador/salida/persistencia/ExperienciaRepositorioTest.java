package ec.edu.uce.camello.adaptador.salida.persistencia;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.ExperienciaRepositorio;

@SpringBootTest
@Transactional
class ExperienciaRepositorioTest {

    @Autowired
    private ExperienciaRepositorio repositorio;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void devuelveLosTerminadosDeCadaCategoria() {
        long dani = crearEstudiante("dani.prueba@uce.edu.ec");
        agregarExperiencia(dani, "SOPORTE_TECNICO", 1);
        agregarExperiencia(dani, "DATOS", 2);

        assertThat(repositorio.terminadosPorCategoria(dani))
                .isEqualTo(Map.of("SOPORTE_TECNICO", 1, "DATOS", 2));
    }

    @Test
    void noMezclaLaExperienciaDeOtraPersona() {
        long dani = crearEstudiante("dani.prueba@uce.edu.ec");
        long sol = crearEstudiante("sol.prueba@uce.edu.ec");
        agregarExperiencia(sol, "AUDIO", 3);

        assertThat(repositorio.terminadosPorCategoria(dani)).isEmpty();
    }

    private long crearEstudiante(String correo) {
        long id = jdbcTemplate.queryForObject("""
                INSERT INTO cuenta (rol, nombre, correo, foto_url)
                VALUES ('ESTUDIANTE', 'Persona de Prueba', ?, '/fotos/prueba.png')
                RETURNING id
                """, Long.class, correo);
        jdbcTemplate.update("INSERT INTO estudiante (cuenta_id) VALUES (?)", id);
        return id;
    }

    private void agregarExperiencia(long estudianteId, String categoria, int cantidad) {
        jdbcTemplate.update("""
                INSERT INTO experiencia (estudiante_id, categoria, cantidad)
                VALUES (?, ?, ?)
                """, estudianteId, categoria, cantidad);
    }
}
