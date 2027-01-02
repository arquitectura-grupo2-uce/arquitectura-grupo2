package ec.edu.uce.camello;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import ec.edu.uce.camello.cuentas.dominio.Rol;
import ec.edu.uce.camello.cuentas.seguridad.TokensDeSesion;

class RecomendacionControladorTest extends PruebaEmparejamientoBase {

    private static final String PERFIL_DANI = """
            {
              "carrera": "Sistemas de Información",
              "sector": null,
              "habilidades": ["Computadoras", "Páginas web", "Excel", "Bases de datos"],
              "clases": [
                {"dia": "MIERCOLES", "desde": "09:00", "hasta": "11:00", "materia": "Programación Web"}
              ],
              "vecesPorGusto": {"ARREGLAR": 3, "CREAR": 1, "ORGANIZAR": 1, "ATENDER": 1}
            }
            """;

    private static final String OFERTA_SOPORTE = """
            {
              "id": 200, "estado": "PUBLICADA", "negocioId": 70,
              "nombreNegocio": "Librería El Portal", "barrio": "La Floresta",
              "titulo": "Soporte técnico en una librería",
              "descripcion": "Mantener las computadoras de la librería.",
              "tareas": ["Revisar equipos"],
              "categoria": "SOPORTE_TECNICO",
              "habilidades": ["Computadoras", "Redes"],
              "turno": {"tipo": "SEMANAL", "dia": "LUNES", "desde": "14:00", "hasta": "18:00"},
              "pagoPorDia": 15.0, "pagoMensualEstimado": 60.0, "formaDePago": "Semanal",
              "fotoUrl": "/fotos/portal.png", "publicadaEn": "2026-12-20T15:00:00Z"
            }
            """;

    private static final String OFERTA_PAGINAS = """
            {
              "id": 201, "estado": "PUBLICADA", "negocioId": 71,
              "nombreNegocio": "Cafetería Central", "barrio": "La Gasca",
              "titulo": "Página web de la cafetería",
              "descripcion": "Hacer la página del local.",
              "tareas": ["Diseñar la página"],
              "categoria": "PAGINAS_WEB",
              "habilidades": ["Páginas web"],
              "turno": {"tipo": "SEMANAL", "dia": "MARTES", "desde": "14:00", "hasta": "18:00"},
              "pagoPorDia": 15.0, "pagoMensualEstimado": 60.0, "formaDePago": "Semanal",
              "fotoUrl": "/fotos/cafeteria.png", "publicadaEn": "2026-12-20T15:00:00Z"
            }
            """;

    private static final String OFERTA_INVENTARIO = """
            {
              "id": 202, "estado": "PUBLICADA", "negocioId": 72,
              "nombreNegocio": "Minimarket Sol", "barrio": "Miraflores",
              "titulo": "Inventario del minimarket",
              "descripcion": "Contar y ordenar el inventario.",
              "tareas": ["Contar productos"],
              "categoria": "INVENTARIO",
              "habilidades": ["Excel", "Inventario"],
              "turno": {"tipo": "SEMANAL", "dia": "MIERCOLES", "desde": "10:00", "hasta": "13:00"},
              "pagoPorDia": 12.0, "pagoMensualEstimado": 48.0, "formaDePago": "Semanal",
              "fotoUrl": "/fotos/minimarket.png", "publicadaEn": "2026-12-20T15:00:00Z"
            }
            """;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private WebApplicationContext contexto;

    @Autowired
    private TokensDeSesion tokens;

    private MockMvc mockMvc;
    private String sesionDeDani;

    @BeforeEach
    void preparar() {
        CUENTAS.limpiar();
        OFERTAS.limpiar();
        jdbcTemplate.update("DELETE FROM bloque_ocupado");
        jdbcTemplate.update("DELETE FROM oferta_guardada");
        jdbcTemplate.update("DELETE FROM experiencia");
        jdbcTemplate.update("DELETE FROM evento_procesado");
        // Dani ya terminó un trabajo de soporte técnico (como en los ejemplos del contrato).
        jdbcTemplate.update("""
                INSERT INTO experiencia (estudiante_id, categoria, cantidad)
                VALUES (10, 'SOPORTE_TECNICO', 1)
                """);

        CUENTAS.responder("/v1/interno/estudiantes/10/perfil", PERFIL_DANI);
        OFERTAS.responder("/v1/interno/ofertas/publicadas",
                "[" + OFERTA_SOPORTE + "," + OFERTA_PAGINAS + "," + OFERTA_INVENTARIO + "]");
        OFERTAS.responder("/v1/interno/ofertas/200", OFERTA_SOPORTE);
        OFERTAS.responder("/v1/interno/ofertas/201", OFERTA_PAGINAS);
        OFERTAS.responder("/v1/interno/ofertas/202", OFERTA_INVENTARIO);

        mockMvc = MockMvcBuilders.webAppContextSetup(contexto).build();
        sesionDeDani = tokens.emitirAcceso(10, 100, Rol.ESTUDIANTE, Instant.now()).token();
    }

    @Test
    void ordenaYPuntuaLasOfertasComoElContrato() throws Exception {
        pedir(get("/recomendaciones"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.elementos[*].oferta.id").value(contains(201, 200, 202)))
                .andExpect(jsonPath("$.elementos[*].afinidad.total").value(contains(81, 67, 58)))
                .andExpect(jsonPath("$.elementos[0].choque").isEmpty())
                .andExpect(jsonPath("$.elementos[2].choque.tipo").value("CLASE"))
                .andExpect(jsonPath("$.elementos[2].choque.con").value("Programación Web"));
    }

    @Test
    void muestraLaOfertaComoLaPideElContrato() throws Exception {
        pedir(get("/recomendaciones/{id}", 200))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.oferta.nombreNegocio").value("Librería El Portal"))
                .andExpect(jsonPath("$.oferta.barrio").value("La Floresta"))
                .andExpect(jsonPath("$.oferta.turno.tipo").value("SEMANAL"))
                .andExpect(jsonPath("$.oferta.turno.dia").value("LUNES"))
                .andExpect(jsonPath("$.oferta.turno.desde").value("14:00"))
                .andExpect(jsonPath("$.oferta.turno.fecha").doesNotExist())
                .andExpect(jsonPath("$.oferta.pagoMensualEstimado").value(60.0))
                .andExpect(jsonPath("$.afinidad.total").value(67));
    }

    @Test
    void exigeSesionDeEstudiante() throws Exception {
        mockMvc.perform(get("/recomendaciones"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("SIN_SESION"));
        String deEmpleador = tokens.emitirAcceso(70, 101, Rol.EMPLEADOR, Instant.now()).token();
        mockMvc.perform(get("/recomendaciones").header(HttpHeaders.AUTHORIZATION, "Bearer " + deEmpleador))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("SIN_PERMISO"));
    }

    @Test
    void elSectorMarcaCercaDeCasaPeroNuncaSaleEnLaRespuesta() throws Exception {
        CUENTAS.responder("/v1/interno/estudiantes/10/perfil",
                PERFIL_DANI.replace("\"sector\": null", "\"sector\": \"Miraflores\""));

        pedir(get("/recomendaciones/{id}", 201))
                .andExpect(jsonPath("$.cercaDeTuCasa").value(true))
                .andExpect(content().string(not(containsString("Miraflores"))))
                .andExpect(content().string(not(containsString("sector"))));
        pedir(get("/recomendaciones/{id}", 200))
                .andExpect(jsonPath("$.cercaDeTuCasa").value(false));
    }

    @Test
    void guardarYQuitarEsIdempotente() throws Exception {
        pedir(put("/guardados/{id}", 200)).andExpect(status().isNoContent());
        pedir(put("/guardados/{id}", 200)).andExpect(status().isNoContent());
        Integer guardadas = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM oferta_guardada WHERE estudiante_id = 10", Integer.class);
        org.junit.jupiter.api.Assertions.assertEquals(1, guardadas);

        pedir(get("/recomendaciones").param("soloGuardadas", "true"))
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.elementos[0].oferta.id").value(200))
                .andExpect(jsonPath("$.elementos[0].guardada").value(true));

        pedir(delete("/guardados/{id}", 200)).andExpect(status().isNoContent());
        pedir(delete("/guardados/{id}", 200)).andExpect(status().isNoContent());
        Integer despues = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM oferta_guardada WHERE estudiante_id = 10", Integer.class);
        org.junit.jupiter.api.Assertions.assertEquals(0, despues);
    }

    @Test
    void evaluacionInternaCalculaChoqueYAfinidadParaPostulaciones() throws Exception {
        mockMvc.perform(get("/interno/emparejamiento/evaluaciones")
                        .param("estudianteId", "10")
                        .param("ofertaId", "200"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estudianteId").value(10))
                .andExpect(jsonPath("$.ofertaId").value(200))
                .andExpect(jsonPath("$.choca").value(false))
                .andExpect(jsonPath("$.afinidad.total").value(67));
    }

    @Test
    void perfilIncompletoDevuelve409() throws Exception {
        CUENTAS.quitar("/v1/interno/estudiantes/10/perfil");
        pedir(get("/recomendaciones"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("PERFIL_INCOMPLETO"));
    }

    @Test
    void siOfertasNoRespondeDevuelve503SinCambiarNada() throws Exception {
        OFERTAS.responder("/v1/interno/ofertas/publicadas", 500, "{}");
        pedir(get("/recomendaciones"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.codigo").value("SERVICIO_NO_DISPONIBLE"))
                .andExpect(jsonPath("$.title").value("Servicio no disponible"));
    }

    private ResultActions pedir(MockHttpServletRequestBuilder peticion) throws Exception {
        return mockMvc.perform(peticion.header(HttpHeaders.AUTHORIZATION, "Bearer " + sesionDeDani));
    }
}
