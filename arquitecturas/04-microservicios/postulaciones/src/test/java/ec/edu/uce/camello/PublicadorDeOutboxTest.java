package ec.edu.uce.camello;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import ec.edu.uce.camello.cuentas.dominio.Rol;
import ec.edu.uce.camello.eventos.PublicadorDeOutbox;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class PublicadorDeOutboxTest extends PruebaPostulacionesBase {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private WebApplicationContext contexto;

    @Autowired
    private PublicadorDeOutbox publicador;

    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mockMvc;

    @BeforeEach
    void prepararPeticiones() {
        mockMvc = MockMvcBuilders.webAppContextSetup(contexto).build();
    }

    @Test
    void publicaUnaSolaVezAunqueSeLlameVariasVeces() throws Exception {
        aceptarPostulacionDeDani();
        assertThat(mensajeria.envios()).isEmpty();
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM evento_saliente WHERE enviado_en IS NULL", Integer.class)).isEqualTo(1);

        publicador.publicarPendientes();
        publicador.publicarPendientes();

        assertThat(mensajeria.envios()).hasSize(1);
        var envio = mensajeria.envios().getFirst();
        assertThat(envio.exchange()).isEqualTo("camello.eventos");
        assertThat(envio.routingKey()).isEqualTo("postulacion.aceptada");
        Map<String, Object> fila = jdbc.queryForMap(
                "SELECT id, enviado_en, intentos, ultimo_error FROM evento_saliente");
        assertThat(fila.get("enviado_en")).isNotNull();
        assertThat(fila.get("intentos")).isEqualTo(1);
        assertThat(fila.get("ultimo_error")).isNull();
        JsonNode sobre = JSON.readTree(envio.cuerpo());
        assertThat(sobre.path("id").asString()).isEqualTo(fila.get("id"));
        assertThat(sobre.path("tipo").asString()).isEqualTo("PostulacionAceptada");
    }

    @Test
    void siRabbitNoRespondeElEventoQuedaPendienteYSePublicaCuandoVuelve() throws Exception {
        aceptarPostulacionDeDani();
        mensajeria.simularCaida(true);

        publicador.publicarPendientes();

        assertThat(mensajeria.envios()).isEmpty();
        Map<String, Object> fallido = jdbc.queryForMap(
                "SELECT enviado_en, intentos, ultimo_error FROM evento_saliente");
        assertThat(fallido.get("enviado_en")).isNull();
        assertThat(fallido.get("intentos")).isEqualTo(1);
        assertThat(fallido.get("ultimo_error").toString()).contains("RabbitMQ no responde");

        // La postulación y el trabajo ya están confirmados aunque el broker esté caído.
        assertThat(jdbc.queryForObject("SELECT estado FROM postulacion", String.class)).isEqualTo("ACEPTADA");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM trabajo", Integer.class)).isEqualTo(1);

        mensajeria.simularCaida(false);
        publicador.publicarPendientes();

        assertThat(mensajeria.envios()).hasSize(1);
        Map<String, Object> enviado = jdbc.queryForMap(
                "SELECT enviado_en, intentos, ultimo_error FROM evento_saliente");
        assertThat(enviado.get("enviado_en")).isNotNull();
        assertThat(enviado.get("intentos")).isEqualTo(2);
        assertThat(enviado.get("ultimo_error")).isNull();
    }

    private void aceptarPostulacionDeDani() throws Exception {
        String sesionDani = sesion(DANI, Rol.ESTUDIANTE);
        String sesionNegocio = sesion(NEGOCIO, Rol.EMPLEADOR);
        mockMvc.perform(post("/postulaciones")
                        .header(HttpHeaders.AUTHORIZATION, sesionDani)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ofertaId\": " + OFERTA_CAFE + "}"))
                .andExpect(status().isCreated());
        long postulacion = jdbc.queryForObject("SELECT id FROM postulacion", Long.class);
        mockMvc.perform(put("/postulaciones/{id}/estado", postulacion)
                        .header(HttpHeaders.AUTHORIZATION, sesionNegocio)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\": \"ACEPTADA\"}"))
                .andExpect(status().isOk());
    }
}
