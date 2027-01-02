package ec.edu.uce.camello;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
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
import org.springframework.web.context.WebApplicationContext;

import ec.edu.uce.camello.cuentas.dominio.Rol;
import ec.edu.uce.camello.eventos.ManejadorDeEventos;

class EventosDeOfertasTest extends PruebaOfertasBase {

    @Autowired
    private WebApplicationContext contexto;

    @Autowired
    private ManejadorDeEventos manejador;

    private MockMvc mockMvc;

    @BeforeEach
    void prepararMockMvc() {
        mockMvc = MockMvcBuilders.webAppContextSetup(contexto).build();
    }

    @Test
    void postulacionAceptadaCierraYEleccionDeshechaReabreConIdempotencia() throws Exception {
        long ofertaId = publicarOferta();
        String aceptada = sobreAceptada("11111111-1111-1111-1111-111111111111", ofertaId);
        String deshecha = sobreDeshecha("22222222-2222-2222-2222-222222222222", ofertaId);

        manejador.recibir(aceptada);
        manejador.recibir(aceptada);

        assertEquals("CERRADA", estadoDe(ofertaId));
        assertEquals(1, contar("evento_procesado"));
        mockMvc.perform(get("/interno/ofertas/publicadas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        manejador.recibir(deshecha);
        manejador.recibir(deshecha);

        assertEquals("PUBLICADA", estadoDe(ofertaId));
        assertEquals(2, contar("evento_procesado"));
        mockMvc.perform(get("/interno/ofertas/publicadas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        // Un evento viejo con el mismo id se ignora y no vuelve a cerrar la oferta.
        manejador.recibir(aceptada);
        assertEquals("PUBLICADA", estadoDe(ofertaId));
        assertEquals(2, contar("evento_procesado"));
    }

    @Test
    void unEventoInvalidoODeOtroTipoNoBloqueaLaCola() throws Exception {
        long ofertaId = publicarOferta();
        String desconocido = """
                {"id":"33333333-3333-3333-3333-333333333333","tipo":"TrabajoTerminado",
                 "version":1,"ocurridoEn":"2026-12-30T15:00:00Z","datos":{"ofertaId":%d}}
                """.formatted(ofertaId);
        String sinDatos = """
                {"id":"44444444-4444-4444-4444-444444444444","tipo":"PostulacionAceptada",
                 "version":1,"ocurridoEn":"2026-12-30T15:00:00Z","datos":{"estudianteId":10}}
                """;

        manejador.recibir("esto no es json");
        manejador.recibir("{}");
        manejador.recibir(desconocido);
        manejador.recibir(sinDatos);

        assertEquals("PUBLICADA", estadoDe(ofertaId));
        assertEquals(0, contar("evento_procesado"));
    }

    private long publicarOferta() throws Exception {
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

    private String estadoDe(long ofertaId) {
        return jdbcTemplate.queryForObject("SELECT estado FROM oferta WHERE id = ?", String.class, ofertaId);
    }

    private int contar(String tabla) {
        Integer total = jdbcTemplate.queryForObject("SELECT count(*) FROM " + tabla, Integer.class);
        return total == null ? 0 : total;
    }

    private static String sobreAceptada(String id, long ofertaId) {
        return """
                {
                  "id": "%s",
                  "tipo": "PostulacionAceptada",
                  "version": 1,
                  "ocurridoEn": "2026-12-30T15:00:00Z",
                  "datos": {
                    "postulacionId": 1,
                    "ofertaId": %d,
                    "estudianteId": 10,
                    "trabajoId": 501,
                    "tituloOferta": "Soporte técnico en librería",
                    "turno": {"tipo": "SEMANAL", "dia": "MARTES", "desde": "14:00", "hasta": "18:00"},
                    "categoria": "SOPORTE_TECNICO"
                  }
                }
                """.formatted(id, ofertaId);
    }

    private static String sobreDeshecha(String id, long ofertaId) {
        return """
                {
                  "id": "%s",
                  "tipo": "EleccionDeshecha",
                  "version": 1,
                  "ocurridoEn": "2026-12-30T15:05:00Z",
                  "datos": {
                    "postulacionId": 1,
                    "ofertaId": %d,
                    "estudianteId": 10,
                    "trabajoId": 501
                  }
                }
                """.formatted(id, ofertaId);
    }
}
