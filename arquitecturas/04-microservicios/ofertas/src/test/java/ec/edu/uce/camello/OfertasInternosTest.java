package ec.edu.uce.camello;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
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

/** Endpoints internos de Ofertas consumidos por Emparejamiento y Postulaciones, y fallo 503 sin Cuentas. */
class OfertasInternosTest extends PruebaOfertasBase {

    @Autowired
    private WebApplicationContext contexto;

    private MockMvc mockMvc;

    @BeforeEach
    void prepararMockMvc() {
        mockMvc = MockMvcBuilders.webAppContextSetup(contexto).build();
    }

    @Test
    void exponeOfertaIndividualPublicadasPorIdsYIdsDelNegocio() throws Exception {
        registrarNegocio(70L, "Cafetería Central", "La Gasca");
        registrarNegocio(71L, "Librería El Portal", "La Floresta");
        String sesion70 = sesion(70L, Rol.EMPLEADOR);
        String sesion71 = sesion(71L, Rol.EMPLEADOR);

        long primera = publicar(sesion70, "Soporte técnico en café", "SOPORTE_TECNICO");
        long cerrada = publicar(sesion70, "Inventario de cafetería", "INVENTARIO");
        long otra = publicar(sesion71, "Página web de librería", "PAGINAS_WEB");
        jdbcTemplate.update("UPDATE oferta SET estado = 'CERRADA' WHERE id = ?", cerrada);

        mockMvc.perform(get("/interno/ofertas/{id}", primera))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value((int) primera))
                .andExpect(jsonPath("$.estado").value("PUBLICADA"))
                .andExpect(jsonPath("$.negocioId").value(70))
                .andExpect(jsonPath("$.nombreNegocio").value("Cafetería Central"))
                .andExpect(jsonPath("$.barrio").value("La Gasca"))
                .andExpect(jsonPath("$.turno.tipo").value("SEMANAL"))
                .andExpect(jsonPath("$.turno.dia").value("MARTES"));

        mockMvc.perform(get("/interno/ofertas/{id}", 999999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NO_EXISTE"));

        mockMvc.perform(get("/interno/ofertas/publicadas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[*].id").value(contains((int) primera, (int) otra)));

        mockMvc.perform(get("/interno/ofertas").param("ids", primera + "," + cerrada + ",999999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[*].id").value(contains((int) primera, (int) cerrada)));

        mockMvc.perform(get("/interno/ofertas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        mockMvc.perform(get("/interno/negocios/{id}/ofertas/ids", 70L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(contains((int) primera, (int) cerrada)));
    }

    @Test
    void buscarUnaOfertaNoLlamaALocalesYDevuelve404SiFaltaOfertaOLocal() throws Exception {
        registrarNegocio(70L, "Cafetería Central", "La Gasca");
        long oferta = publicar(sesion(70L, Rol.EMPLEADOR), "Soporte técnico en café", "SOPORTE_TECNICO");

        // Si /negocios/locales fallara o estuviera caído, buscar una sola oferta no debe enterarse.
        CUENTAS.simularCaida("/v1/interno/negocios/locales");

        mockMvc.perform(get("/interno/ofertas/{id}", oferta))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value((int) oferta))
                .andExpect(jsonPath("$.nombreNegocio").value("Cafetería Central"))
                .andExpect(jsonPath("$.barrio").value("La Gasca"));

        mockMvc.perform(get("/ofertas/{id}", oferta)
                        .header(HttpHeaders.AUTHORIZATION, sesion(10L, Rol.ESTUDIANTE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value((int) oferta))
                .andExpect(jsonPath("$.nombreNegocio").value("Cafetería Central"))
                .andExpect(jsonPath("$.barrio").value("La Gasca"));

        // Si la oferta no existe, no llama a Cuentas y responde 404 aunque /local falle.
        CUENTAS.simularCaida("/v1/interno/negocios/70/local");
        mockMvc.perform(get("/interno/ofertas/{id}", 999999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NO_EXISTE"));

        // Si la oferta existe pero el negocio ya no tiene local (404 en Cuentas), responde 404.
        CUENTAS.limpiar();
        mockMvc.perform(get("/interno/ofertas/{id}", oferta))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NO_EXISTE"));
    }

    @Test
    void siCuentasEstaCaidaLosInternosDeOfertasDevuelven503() throws Exception {
        registrarNegocio(70L, "Cafetería Central", "La Gasca");
        long oferta = publicar(sesion(70L, Rol.EMPLEADOR), "Soporte técnico en café", "SOPORTE_TECNICO");

        CUENTAS.simularCaida("/v1/interno/negocios/70/local");
        mockMvc.perform(get("/interno/ofertas/{id}", oferta))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.codigo").value("SERVICIO_NO_DISPONIBLE"))
                .andExpect(jsonPath("$.title").value("Servicio no disponible"));

        CUENTAS.simularCaida("/v1/interno/negocios/locales");
        mockMvc.perform(get("/interno/ofertas/publicadas"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.codigo").value("SERVICIO_NO_DISPONIBLE"));

        mockMvc.perform(get("/interno/ofertas").param("ids", String.valueOf(oferta)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.codigo").value("SERVICIO_NO_DISPONIBLE"));
    }

    private long publicar(String sesion, String titulo, String categoria) throws Exception {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("titulo", titulo);
        cuerpo.put("descripcion", "Descripción válida de al menos diez caracteres.");
        cuerpo.put("tareas", List.of("Revisar equipos"));
        cuerpo.put("categoria", categoria);
        cuerpo.put("habilidades", List.of("Computadoras"));
        cuerpo.put("turno", Map.of("tipo", "SEMANAL", "dia", "MARTES", "desde", "14:00", "hasta", "18:00"));
        cuerpo.put("pagoPorDia", new BigDecimal("15"));
        cuerpo.put("formaDePago", "EFECTIVO");
        MvcResult resultado = mockMvc.perform(post("/ofertas")
                        .header("Authorization", sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(cuerpo)))
                .andExpect(status().isCreated())
                .andReturn();
        return JSON.readTree(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .get("id").asLong();
    }
}
