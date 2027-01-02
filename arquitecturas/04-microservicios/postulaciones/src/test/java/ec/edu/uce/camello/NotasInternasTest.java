package ec.edu.uce.camello;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import ec.edu.uce.camello.cuentas.dominio.Rol;

class NotasInternasTest extends PruebaPostulacionesBase {

    @Autowired
    private WebApplicationContext contexto;

    private MockMvc mockMvc;

    @BeforeEach
    void prepararPeticiones() {
        mockMvc = MockMvcBuilders.webAppContextSetup(contexto).build();
    }

    @Test
    void sinCalificacionesDevuelvePromedioVacioYCero() throws Exception {
        mockMvc.perform(get("/interno/notas/estudiantes/{id}", DANI))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.promedio").value(nullValue()))
                .andExpect(jsonPath("$.cantidad").value(0));
        mockMvc.perform(get("/interno/notas/negocios/{id}", NEGOCIO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.promedio").value(nullValue()))
                .andExpect(jsonPath("$.cantidad").value(0));
        mockMvc.perform(get("/interno/negocios/{id}/estudiantes-que-trabajaron", NEGOCIO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cantidad").value(0));
    }

    @Test
    void cuentaNotasVisiblesYEstudiantesQueTerminaronUnTrabajo() throws Exception {
        long trabajo = contratarYEmpezar();
        calificar(trabajo, sesion(NEGOCIO, Rol.EMPLEADOR), "{\"nota\": 4}");
        calificar(trabajo, sesion(DANI, Rol.ESTUDIANTE), "{\"nota\": 5}");

        mockMvc.perform(get("/interno/notas/estudiantes/{id}", DANI))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.promedio").value(4.0))
                .andExpect(jsonPath("$.cantidad").value(1));
        mockMvc.perform(get("/interno/notas/negocios/{id}", NEGOCIO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.promedio").value(5.0))
                .andExpect(jsonPath("$.cantidad").value(1));
        // Todavía no ha terminado el trabajo.
        mockMvc.perform(get("/interno/negocios/{id}/estudiantes-que-trabajaron", NEGOCIO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cantidad").value(0));

        mockMvc.perform(put("/trabajos/{id}/estado", trabajo)
                        .header(HttpHeaders.AUTHORIZATION, sesion(NEGOCIO, Rol.EMPLEADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\": \"TERMINADO\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/interno/negocios/{id}/estudiantes-que-trabajaron", NEGOCIO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cantidad").value(1));
    }

    @Test
    void siOfertasNoRespondeAlCalcularLaNotaDelNegocioDevuelve503() throws Exception {
        OFERTAS.simularCaida("/v1/interno/negocios/70/ofertas/ids");

        mockMvc.perform(get("/interno/notas/negocios/{id}", NEGOCIO))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.codigo").value("SERVICIO_NO_DISPONIBLE"));
    }

    private long contratarYEmpezar() throws Exception {
        String sesionDani = sesion(DANI, Rol.ESTUDIANTE);
        String sesionNegocio = sesion(NEGOCIO, Rol.EMPLEADOR);
        mockMvc.perform(post("/postulaciones")
                        .header(HttpHeaders.AUTHORIZATION, sesionDani)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ofertaId\": " + OFERTA_CAFE + "}"))
                .andExpect(status().isCreated());
        long postulacion = jdbcTemplate.queryForObject("SELECT id FROM postulacion", Long.class);
        mockMvc.perform(put("/postulaciones/{id}/estado", postulacion)
                        .header(HttpHeaders.AUTHORIZATION, sesionNegocio)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\": \"ACEPTADA\"}"))
                .andExpect(status().isOk());
        long trabajo = jdbcTemplate.queryForObject("SELECT id FROM trabajo", Long.class);
        mockMvc.perform(put("/trabajos/{id}/estado", trabajo)
                        .header(HttpHeaders.AUTHORIZATION, sesionNegocio)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\": \"EN_CURSO\"}"))
                .andExpect(status().isOk());
        return trabajo;
    }

    private void calificar(long trabajo, String sesion, String cuerpo) throws Exception {
        mockMvc.perform(post("/trabajos/{id}/calificaciones", trabajo)
                        .header(HttpHeaders.AUTHORIZATION, sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isCreated());
    }
}
