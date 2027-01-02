package ec.edu.uce.camello;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import ec.edu.uce.camello.cuentas.dominio.Rol;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class TrabajoControladorTest extends PruebaPostulacionesBase {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private WebApplicationContext contexto;

    private MockMvc mockMvc;
    private String sesionDeDani;
    private String sesionDeAna;
    private String sesionDelNegocio;
    private String sesionDeOtroNegocio;

    @BeforeEach
    void prepararSesiones() {
        mockMvc = MockMvcBuilders.webAppContextSetup(contexto).build();
        sesionDeDani = sesion(DANI, Rol.ESTUDIANTE);
        sesionDeAna = sesion(ANA, Rol.ESTUDIANTE);
        sesionDelNegocio = sesion(NEGOCIO, Rol.EMPLEADOR);
        sesionDeOtroNegocio = sesion(OTRO_NEGOCIO, Rol.EMPLEADOR);
    }

    @Test
    void losDosVenElTrabajoConLaDireccionExacta() throws Exception {
        contratar(OFERTA_CAFE);

        for (String sesion : new String[] {sesionDeDani, sesionDelNegocio}) {
            ver("/trabajos", sesion)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(1))
                    .andExpect(jsonPath("$[0].estado").value("POR_EMPEZAR"))
                    .andExpect(jsonPath("$[0].direccion").value("Calle de Prueba N12-34"))
                    .andExpect(jsonPath("$[0].estudiante.nombre").value("Dani Paredes"))
                    .andExpect(jsonPath("$[0].puedoCalificar").value(false));
        }
    }

    @Test
    void terminarEncolaTrabajoTerminadoYLiberaElHorario() throws Exception {
        long trabajo = contratar(OFERTA_CAFE);

        avanzar(trabajo, "EN_CURSO")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("EN_CURSO"))
                .andExpect(jsonPath("$.puedoCalificar").value(true));
        avanzar(trabajo, "TERMINADO").andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("TERMINADO"));

        List<String> cuerpos = jdbcTemplate.queryForList(
                "SELECT cuerpo FROM evento_saliente WHERE tipo = 'TrabajoTerminado'", String.class);
        assertThat(cuerpos).hasSize(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT routing_key FROM evento_saliente WHERE tipo = 'TrabajoTerminado'", String.class))
                .isEqualTo("trabajo.terminado");
        JsonNode evento = JSON.readTree(cuerpos.getFirst());
        JsonNode datos = evento.path("datos");
        assertThat(datos.path("trabajoId").asLong()).isEqualTo(trabajo);
        assertThat(datos.path("ofertaId").asLong()).isEqualTo(OFERTA_CAFE);
        assertThat(datos.path("estudianteId").asLong()).isEqualTo(DANI);
        assertThat(datos.path("categoria").asString()).isEqualTo("PAGINAS_WEB");
        assertThat(datos.has("postulacionId")).isFalse();

        esperarConflicto(avanzar(trabajo, "EN_CURSO"), "CAMBIO_NO_PERMITIDO")
                .andExpect(jsonPath("$.detail").value("Un trabajo terminado no se puede reabrir."));
        // El evento ya se guardó una sola vez, aunque el reintento no cambie nada.
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM evento_saliente WHERE tipo = 'TrabajoTerminado'", Integer.class))
                .isEqualTo(1);
    }

    @Test
    void unTrabajoDeUnSoloDiaTerminaDirectoYSeCalificaEnSuMes() throws Exception {
        evaluacion(DANI, OFERTA_UN_DIA, 30, 12, 6, 4, false, null);
        long deUnDia = contratar(OFERTA_UN_DIA);

        esperarConflicto(avanzar(deUnDia, "EN_CURSO"), "CAMBIO_NO_PERMITIDO");
        esperarConflicto(calificar(deUnDia, sesionDeDani, "{\"nota\": 5}"), "TRABAJO_SIN_EMPEZAR")
                .andExpect(jsonPath("$.detail").value("Podrás calificar cuando termine."));

        avanzar(deUnDia, "TERMINADO").andExpect(status().isOk());

        calificar(deUnDia, sesionDeDani, "{\"nota\": 5}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.periodo").value("2026-12"))
                .andExpect(jsonPath("$.mia.nota").value(5))
                .andExpect(jsonPath("$.visible").value(false));

        candadoNotaTerminada(deUnDia);
    }

    private void candadoNotaTerminada(long deUnDia) {
        Integer calificaciones = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM calificacion WHERE trabajo_id = ?", Integer.class, deUnDia);
        assertThat(calificaciones).isEqualTo(1);
    }

    @Test
    void laNotaDelOtroSeVeSoloCuandoCalificanLosDos() throws Exception {
        long trabajo = contratar(OFERTA_CAFE);
        avanzar(trabajo, "EN_CURSO");

        calificar(trabajo, sesionDelNegocio, """
                {"nota": 4, "etiquetas": ["RESUELVE_SOLO", "FUE_PUNTUAL"], "comentario": "Dejó todo funcionando."}
                """).andExpect(status().isCreated()).andExpect(jsonPath("$.visible").value(false));

        ver("/trabajos/" + trabajo + "/calificaciones", sesionDeDani)
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Dejó todo funcionando."))));
        mockMvc.perform(get("/calificaciones").param("cuentaId", String.valueOf(DANI))
                        .header(HttpHeaders.AUTHORIZATION, sesionDeDani))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        calificar(trabajo, sesionDeDani, "{\"nota\": 5, \"etiquetas\": [\"PAGO_A_TIEMPO\"]}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.visible").value(true))
                .andExpect(jsonPath("$.mia.autor").value("Dani Paredes, Sistemas de Información"))
                .andExpect(jsonPath("$.mia.comentario").doesNotExist())
                .andExpect(jsonPath("$.delOtro.autor").value("Cafetería Central"))
                .andExpect(jsonPath("$.delOtro.nota").value(4));

        mockMvc.perform(get("/calificaciones").param("cuentaId", String.valueOf(DANI))
                        .header(HttpHeaders.AUTHORIZATION, sesionDelNegocio))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].comentario").value("Dejó todo funcionando."))
                .andExpect(jsonPath("$[0].tituloDelTrabajo").value("Página web de la cafetería"));
        mockMvc.perform(get("/calificaciones").param("cuentaId", String.valueOf(NEGOCIO))
                        .header(HttpHeaders.AUTHORIZATION, sesionDeDani))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nota").value(5))
                .andExpect(jsonPath("$[0].autor").value("Dani Paredes, Sistemas de Información"));

        List<String> eventos = jdbcTemplate.queryForList(
                "SELECT cuerpo FROM evento_saliente WHERE tipo = 'CalificacionesVisibles'", String.class);
        assertThat(eventos).hasSize(1);
        JsonNode datos = JSON.readTree(eventos.getFirst()).path("datos");
        assertThat(datos.path("trabajoId").asLong()).isEqualTo(trabajo);
        assertThat(datos.path("negocioId").asLong()).isEqualTo(NEGOCIO);
        assertThat(datos.path("periodo").asString()).isNotBlank();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT routing_key FROM evento_saliente WHERE tipo = 'CalificacionesVisibles'",
                String.class)).isEqualTo("calificaciones.visibles");

        mockMvc.perform(get("/interno/notas/estudiantes/{id}", DANI))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.promedio").value(4.0))
                .andExpect(jsonPath("$.cantidad").value(1));
    }

    @Test
    void noSePuedeCalificarAntesNiDosVeces() throws Exception {
        long trabajo = contratar(OFERTA_CAFE);
        esperarConflicto(calificar(trabajo, sesionDeDani, "{\"nota\": 5}"), "TRABAJO_SIN_EMPEZAR");
        avanzar(trabajo, "EN_CURSO");
        calificar(trabajo, sesionDeDani, "{\"nota\": 5}").andExpect(status().isCreated());

        esperarConflicto(calificar(trabajo, sesionDeDani, "{\"nota\": 1}"), "YA_CALIFICASTE");
        ver("/trabajos", sesionDeDani).andExpect(jsonPath("$[0].puedoCalificar").value(false));
        ver("/trabajos", sesionDelNegocio).andExpect(jsonPath("$[0].puedoCalificar").value(true));
    }

    @Test
    void soloParticipanElEstudianteYElNegocio() throws Exception {
        long trabajo = contratar(OFERTA_CAFE);
        avanzar(trabajo, "EN_CURSO");

        for (String sesion : new String[] {sesionDeAna, sesionDeOtroNegocio}) {
            calificar(trabajo, sesion, "{\"nota\": 5}").andExpect(status().isForbidden());
            ver("/trabajos/" + trabajo + "/calificaciones", sesion).andExpect(status().isForbidden());
        }
        cambiarEstado(trabajo, sesionDeOtroNegocio, "TERMINADO").andExpect(status().isForbidden());
        cambiarEstado(trabajo, sesionDeDani, "TERMINADO").andExpect(status().isForbidden());
    }

    @Test
    void revisaLaNotaLasEtiquetasYElComentario() throws Exception {
        long trabajo = contratar(OFERTA_CAFE);
        avanzar(trabajo, "EN_CURSO");

        esperarCampo(calificar(trabajo, sesionDeDani, "{\"nota\": 6}"), "nota");
        esperarCampo(calificar(trabajo, sesionDeDani, "{}"), "nota");
        esperarCampo(calificar(trabajo, sesionDeDani,
                "{\"nota\": 5, \"etiquetas\": [\"FUE_PUNTUAL\"]}"), "etiquetas");
        esperarCampo(calificar(trabajo, sesionDeDani,
                "{\"nota\": 5, \"etiquetas\": [\"PAGO_A_TIEMPO\", \"PAGO_A_TIEMPO\"]}"), "etiquetas");
        esperarCampo(calificar(trabajo, sesionDeDani,
                "{\"nota\": 5, \"comentario\": \"" + "a".repeat(301) + "\"}"), "comentario");
        esperarCampo(avanzar(trabajo, "POR_EMPEZAR"), "estado");
        calificar(trabajo, sesionDeDani, "{\"nota\": 4.7}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"));
    }

    @Test
    void rechazaComentarioConCaracterNuloYNoGuardaLaCalificacion() throws Exception {
        long trabajo = contratar(OFERTA_CAFE);
        avanzar(trabajo, "EN_CURSO");

        calificar(trabajo, sesionDeDani, "{\"nota\": 5, \"comentario\": \"Dejó todo\\u0000 funcionando.\"}")
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.campos[0].campo").value("comentario"))
                .andExpect(jsonPath("$.campos[0].mensaje")
                        .value("El texto contiene un carácter no permitido."));

        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM calificacion WHERE trabajo_id = ?", Integer.class, trabajo)).isZero();
        ver("/trabajos/" + trabajo + "/calificaciones", sesionDeDani)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void avisaSiNoExiste() throws Exception {
        avanzar(999999999, "EN_CURSO").andExpect(status().isNotFound());
        calificar(999999999, sesionDeDani, "{\"nota\": 5}").andExpect(status().isNotFound());
        mockMvc.perform(get("/calificaciones").param("cuentaId", "999999999")
                        .header(HttpHeaders.AUTHORIZATION, sesionDeDani))
                .andExpect(status().isNotFound());
    }

    @Test
    void listaDelMasNuevoAlMasAntiguoYFiltraPorEstado() throws Exception {
        long primero = contratar(OFERTA_CAFE);
        long segundo = contratar(OFERTA_SOPORTE);
        avanzar(segundo, "EN_CURSO").andExpect(status().isOk());

        ver("/trabajos", sesionDeDani)
                .andExpect(jsonPath("$[*].id").value(contains((int) segundo, (int) primero)));
        ver("/trabajos?estado=EN_CURSO", sesionDeDani)
                .andExpect(jsonPath("$[*].id").value(contains((int) segundo)));
    }

    @Test
    void siCuentasNoRespondeAlAvanzarDevuelve503YSinCambios() throws Exception {
        long trabajo = contratar(OFERTA_CAFE);
        CUENTAS.simularCaida("/v1/interno/estudiantes/10/postulante");

        avanzar(trabajo, "EN_CURSO")
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.codigo").value("SERVICIO_NO_DISPONIBLE"));
        assertThat(jdbcTemplate.queryForObject(
                "SELECT estado FROM trabajo WHERE id = ?", String.class, trabajo))
                .isEqualTo("POR_EMPEZAR");
    }

    @Test
    void siOfertasNoRespondeAlListarDevuelve503() throws Exception {
        contratar(OFERTA_CAFE);
        OFERTAS.simularCaida("/v1/interno/ofertas");

        ver("/trabajos", sesionDeDani)
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.codigo").value("SERVICIO_NO_DISPONIBLE"));
        // Mientras tanto, el trabajo sigue en la base de Postulaciones.
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM trabajo", Integer.class)).isEqualTo(1);
    }

    private long contratar(long ofertaId) {
        try {
            mockMvc.perform(post("/postulaciones")
                            .header(HttpHeaders.AUTHORIZATION, sesionDeDani)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"ofertaId\": " + ofertaId + "}"))
                    .andExpect(status().isCreated());
            long postulacion = jdbcTemplate.queryForObject("""
                    SELECT id FROM postulacion WHERE oferta_id = ? AND estudiante_id = ?
                    """, Long.class, ofertaId, DANI);
            mockMvc.perform(put("/postulaciones/{id}/estado", postulacion)
                            .header(HttpHeaders.AUTHORIZATION, sesionDelNegocio)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"estado\": \"ACEPTADA\"}"))
                    .andExpect(status().isOk());
            return jdbcTemplate.queryForObject(
                    "SELECT id FROM trabajo WHERE postulacion_id = ?", Long.class, postulacion);
        } catch (Exception error) {
            throw new IllegalStateException(error);
        }
    }

    private ResultActions ver(String ruta, String sesion) throws Exception {
        return mockMvc.perform(get(ruta).header(HttpHeaders.AUTHORIZATION, sesion));
    }

    private ResultActions avanzar(long trabajoId, String estado) throws Exception {
        return cambiarEstado(trabajoId, sesionDelNegocio, estado);
    }

    private ResultActions cambiarEstado(long trabajoId, String sesion, String estado) throws Exception {
        return mockMvc.perform(put("/trabajos/{id}/estado", trabajoId)
                .header(HttpHeaders.AUTHORIZATION, sesion)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"estado\": \"" + estado + "\"}"));
    }

    private ResultActions calificar(long trabajoId, String sesion, String cuerpo) throws Exception {
        return mockMvc.perform(post("/trabajos/{id}/calificaciones", trabajoId)
                .header(HttpHeaders.AUTHORIZATION, sesion)
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo));
    }

    private static ResultActions esperarConflicto(ResultActions respuesta, String codigo) throws Exception {
        return respuesta.andExpect(status().isConflict()).andExpect(jsonPath("$.codigo").value(codigo));
    }

    private static void esperarCampo(ResultActions respuesta, String campo) throws Exception {
        respuesta.andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos[0].campo").value(campo));
    }
}
