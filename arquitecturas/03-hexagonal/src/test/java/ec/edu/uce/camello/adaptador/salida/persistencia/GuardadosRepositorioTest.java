package ec.edu.uce.camello.adaptador.salida.persistencia;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;

import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.GuardadosRepositorio;
import ec.edu.uce.pruebas.ApoyoDePruebas;

@SpringBootTest
@ActiveProfiles("test")
class GuardadosRepositorioTest {

    @Autowired
    private GuardadosRepositorio repositorio;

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

    private final long dani = 10L;
    private final long oferta = 20L;

    @BeforeEach
    void limpiar() {
        ApoyoDePruebas.limpiar(
                jdbcTemplate, jdbcPostulaciones, mongoOfertas, mongoEmparejamiento, redis);
    }

    @Test
    void guardarDosVecesDejaUnaSola() {
        repositorio.guardar(dani, oferta);
        repositorio.guardar(dani, oferta);

        assertThat(repositorio.guardadasPor(dani)).containsExactly(oferta);
        Document doc = mongoEmparejamiento.getCollection("estudiante")
                .find(Filters.eq("_id", dani))
                .first();
        assertThat(doc).isNotNull();
        assertThat(doc.getList("guardadas", Document.class, List.of())).hasSize(1);
    }

    @Test
    void quitarDosVecesNoFalla() {
        repositorio.guardar(dani, oferta);

        repositorio.quitar(dani, oferta);
        repositorio.quitar(dani, oferta);

        assertThat(repositorio.guardadasPor(dani)).isEmpty();
    }
}
