package ec.edu.uce.camello;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

import ec.edu.uce.camello.cuentas.dominio.Rol;
import ec.edu.uce.camello.eventos.OutboxRepositorio;
import ec.edu.uce.camello.eventos.PublicadorDeOutbox;
import tools.jackson.databind.JsonNode;

class PublicadorDeOutboxTest extends PruebaOfertasBase {

    @Autowired
    private WebApplicationContext contexto;

    @Autowired
    private PublicadorDeOutbox publicador;

    @Autowired
    private OutboxRepositorio outbox;

    @Autowired
    private TransactionTemplate transacciones;

    private MockMvc mockMvc;

    @BeforeEach
    void prepararPeticiones() {
        mockMvc = MockMvcBuilders.webAppContextSetup(contexto).build();
    }

    @Test
    void guardaOfertaPublicadaEnLaMismaTransaccionYPublicaUnaSolaVez() throws Exception {
        long ofertaId = publicarOfertaDeNegocio70();
        assertThat(mensajeria.envios()).isEmpty();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM evento_saliente WHERE enviado_en IS NULL", Integer.class)).isEqualTo(1);

        publicador.publicarPendientes();
        publicador.publicarPendientes();

        assertThat(mensajeria.envios()).hasSize(1);
        var envio = mensajeria.envios().getFirst();
        assertThat(envio.exchange()).isEqualTo("camello.eventos");
        assertThat(envio.routingKey()).isEqualTo("oferta.publicada");

        Map<String, Object> fila = jdbcTemplate.queryForMap(
                "SELECT id, enviado_en, intentos, ultimo_error FROM evento_saliente");
        assertThat(fila.get("enviado_en")).isNotNull();
        assertThat(fila.get("intentos")).isEqualTo(1);
        assertThat(fila.get("ultimo_error")).isNull();

        JsonNode sobre = JSON.readTree(envio.cuerpo());
        assertThat(sobre.path("id").asString()).isEqualTo(fila.get("id"));
        assertThat(sobre.path("tipo").asString()).isEqualTo("OfertaPublicada");
        assertThat(sobre.path("version").asInt()).isEqualTo(1);
        assertThat(sobre.path("datos").path("ofertaId").asLong()).isEqualTo(ofertaId);
        assertThat(sobre.path("datos").path("negocioId").asLong()).isEqualTo(70L);
        assertThat(sobre.path("datos").path("categoria").asString()).isEqualTo("SOPORTE_TECNICO");
    }

    @Test
    void siRabbitNoRespondeElEventoQuedaPendienteYSeReintentaCuandoVuelve() throws Exception {
        publicarOfertaDeNegocio70();
        mensajeria.simularCaida(true);

        publicador.publicarPendientes();

        assertThat(mensajeria.envios()).isEmpty();
        Map<String, Object> fallido = jdbcTemplate.queryForMap(
                "SELECT enviado_en, intentos, ultimo_error FROM evento_saliente");
        assertThat(fallido.get("enviado_en")).isNull();
        assertThat(fallido.get("intentos")).isEqualTo(1);
        assertThat(fallido.get("ultimo_error").toString()).contains("RabbitMQ no responde");

        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM oferta", Integer.class)).isEqualTo(1);

        mensajeria.simularCaida(false);
        publicador.publicarPendientes();

        assertThat(mensajeria.envios()).hasSize(1);
        Map<String, Object> enviado = jdbcTemplate.queryForMap(
                "SELECT enviado_en, intentos, ultimo_error FROM evento_saliente");
        assertThat(enviado.get("enviado_en")).isNotNull();
        assertThat(enviado.get("intentos")).isEqualTo(2);
        assertThat(enviado.get("ultimo_error")).isNull();
    }

    @Test
    void siFallaLaTransaccionSeRevierteElCambioYElEventoSaliente() {
        assertThatThrownBy(() -> transacciones.executeWithoutResult(estado -> {
            jdbcTemplate.update("""
                    INSERT INTO oferta (
                        negocio_id, titulo, descripcion, categoria, tipo_turno, dia,
                        desde, hasta, pago_por_dia, forma_de_pago
                    )
                    VALUES (70, 'Oferta fallida', 'Descripción válida de prueba.', 'SOPORTE_TECNICO',
                            'SEMANAL', 'MARTES', '14:00', '18:00', 15, 'EFECTIVO')
                    """);
            outbox.guardar("id-fallo", "OfertaPublicada", "oferta.publicada", "{}", Instant.now());
            throw new IllegalStateException("Fallo dentro de la transacción");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM oferta", Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM evento_saliente", Integer.class)).isZero();
    }

    private long publicarOfertaDeNegocio70() throws Exception {
        registrarNegocio(70L, "Librería El Portal", "La Floresta");
        Map<String, Object> cuerpo = Map.of(
                "titulo", "Soporte técnico en librería",
                "descripcion", "Revisar computadoras y la red del local.",
                "tareas", List.of("Limpiar equipos"),
                "categoria", "SOPORTE_TECNICO",
                "habilidades", List.of("Computadoras"),
                "turno", Map.of("tipo", "SEMANAL", "dia", "MARTES", "desde", "14:00", "hasta", "18:00"),
                "pagoPorDia", new BigDecimal("15"),
                "formaDePago", "EFECTIVO");
        MvcResult resultado = mockMvc.perform(post("/ofertas")
                        .header(HttpHeaders.AUTHORIZATION, sesion(70L, Rol.EMPLEADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(cuerpo)))
                .andExpect(status().isCreated())
                .andReturn();
        return JSON.readTree(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .get("id").asLong();
    }
}
