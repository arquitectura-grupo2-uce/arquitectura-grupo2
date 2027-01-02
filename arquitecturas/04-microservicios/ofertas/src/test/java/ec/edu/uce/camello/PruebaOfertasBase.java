package ec.edu.uce.camello;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import ec.edu.uce.camello.cuentas.dominio.Rol;
import ec.edu.uce.camello.cuentas.seguridad.TokensDeSesion;
import ec.edu.uce.camello.eventos.Mensajeria;
import ec.edu.uce.camello.pruebas.StubHttp;
import tools.jackson.databind.json.JsonMapper;

/**
 * Simula por HTTP a Cuentas y sustituye RabbitMQ por una mensajería de prueba.
 * Ofertas nunca lee la base de Cuentas.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(PruebaOfertasBase.ConfiguracionDePrueba.class)
public abstract class PruebaOfertasBase {

    protected static final StubHttp CUENTAS = crear();
    protected static final JsonMapper JSON = JsonMapper.builder().build();

    private final Map<Long, Map<String, Object>> localesRegistrados = new LinkedHashMap<>();

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(CUENTAS::close));
    }

    private static StubHttp crear() {
        try {
            return new StubHttp();
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    @DynamicPropertySource
    static void apuntarClientes(DynamicPropertyRegistry registro) {
        registro.add("camello.servicios.cuentas.url", CUENTAS::url);
    }

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    @Autowired
    protected MensajeriaDePrueba mensajeria;

    @Autowired
    private TokensDeSesion tokens;

    /** Cabecera Authorization válida para una cuenta con ese rol. */
    protected String sesion(long cuentaId, Rol rol) {
        return "Bearer " + tokens.emitirAcceso(cuentaId, cuentaId + 1000, rol, Instant.now()).token();
    }

    protected void registrarNegocio(long negocioId, String nombre, String barrio) {
        CUENTAS.responder("/v1/interno/cuentas/" + negocioId + "/rol", "{\"rol\":\"EMPLEADOR\"}");
        CUENTAS.responder("/v1/interno/negocios/" + negocioId + "/local",
                JSON.writeValueAsString(Map.of("nombre", nombre, "barrio", barrio)));
        Map<String, Object> local = new LinkedHashMap<>();
        local.put("negocioId", negocioId);
        local.put("nombre", nombre);
        local.put("barrio", barrio);
        localesRegistrados.put(negocioId, local);
        actualizarLocalesEnStub();
    }

    protected void registrarNegocioSinPerfil(long negocioId) {
        CUENTAS.responder("/v1/interno/cuentas/" + negocioId + "/rol", "{\"rol\":\"EMPLEADOR\"}");
        CUENTAS.quitar("/v1/interno/negocios/" + negocioId + "/local");
        localesRegistrados.remove(negocioId);
        actualizarLocalesEnStub();
    }

    protected void registrarEstudiante(long estudianteId) {
        CUENTAS.responder("/v1/interno/cuentas/" + estudianteId + "/rol", "{\"rol\":\"ESTUDIANTE\"}");
    }

    private void actualizarLocalesEnStub() {
        CUENTAS.responder("/v1/interno/negocios/locales",
                JSON.writeValueAsString(List.copyOf(localesRegistrados.values())));
    }

    @BeforeEach
    void limpiarBaseYStubsBase() {
        jdbcTemplate.update("DELETE FROM evento_procesado");
        jdbcTemplate.update("DELETE FROM evento_saliente");
        jdbcTemplate.update("DELETE FROM oferta_tarea");
        jdbcTemplate.update("DELETE FROM oferta_habilidad");
        jdbcTemplate.update("DELETE FROM oferta");

        CUENTAS.limpiar();
        localesRegistrados.clear();
        actualizarLocalesEnStub();
        mensajeria.limpiar();
    }

    @TestConfiguration
    static class ConfiguracionDePrueba {

        @Bean
        MensajeriaDePrueba mensajeriaDePrueba() {
            return new MensajeriaDePrueba();
        }
    }

    /** Sustituye a RabbitMQ: guarda lo que se publica y puede simular que el broker está caído. */
    public static class MensajeriaDePrueba implements Mensajeria {

        private final List<Envio> envios = new CopyOnWriteArrayList<>();
        private volatile boolean caido;

        @Override
        public void publicar(String exchange, String routingKey, String cuerpo) {
            if (caido) {
                throw new IllegalStateException("RabbitMQ no responde");
            }
            envios.add(new Envio(exchange, routingKey, cuerpo));
        }

        public List<Envio> envios() {
            return List.copyOf(envios);
        }

        public void simularCaida(boolean caido) {
            this.caido = caido;
        }

        public void limpiar() {
            envios.clear();
            caido = false;
        }

        public record Envio(String exchange, String routingKey, String cuerpo) {
        }
    }
}
