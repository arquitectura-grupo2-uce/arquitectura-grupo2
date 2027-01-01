package ec.edu.uce.camello.adaptador.salida.persistencia;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import com.mongodb.client.MongoDatabase;

import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.ExperienciaRepositorio;
import ec.edu.uce.pruebas.ApoyoDePruebas;

@SpringBootTest
@ActiveProfiles("test")
class ExperienciaRepositorioTest {

    @Autowired
    private ExperienciaRepositorio repositorio;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    @Qualifier("jdbcPostulaciones")
    private JdbcTemplate jdbcPostulaciones;

    @Autowired
    @Qualifier("mongoOfertas")
    private MongoDatabase mongoOfertas;

    @Autowired
    @Qualifier("mongoEmparejamiento")
    private MongoDatabase mongoEmparejamiento;

    @Autowired
    private StringRedisTemplate redis;

    @BeforeEach
    void limpiar() {
        ApoyoDePruebas.limpiar(
                jdbcTemplate, jdbcPostulaciones, mongoOfertas, mongoEmparejamiento, redis);
    }

    @Test
    void devuelveLosTerminadosDeCadaCategoria() {
        repositorio.sumarTerminado(1L, 101L, "SOPORTE_TECNICO");
        repositorio.sumarTerminado(1L, 102L, "DATOS");
        repositorio.sumarTerminado(1L, 103L, "DATOS");

        assertThat(repositorio.terminadosPorCategoria(1L))
                .isEqualTo(Map.of("SOPORTE_TECNICO", 1, "DATOS", 2));
    }

    @Test
    void noDuplicaLaExperienciaSiElMismoTrabajoSeSumaDosVeces() {
        repositorio.sumarTerminado(1L, 101L, "SOPORTE_TECNICO");
        repositorio.sumarTerminado(1L, 101L, "SOPORTE_TECNICO");

        assertThat(repositorio.terminadosPorCategoria(1L))
                .isEqualTo(Map.of("SOPORTE_TECNICO", 1));
    }

    @Test
    void noMezclaLaExperienciaDeOtraPersona() {
        repositorio.sumarTerminado(2L, 201L, "AUDIO");
        repositorio.sumarTerminado(2L, 202L, "AUDIO");
        repositorio.sumarTerminado(2L, 203L, "AUDIO");

        assertThat(repositorio.terminadosPorCategoria(1L)).isEmpty();
    }
}
