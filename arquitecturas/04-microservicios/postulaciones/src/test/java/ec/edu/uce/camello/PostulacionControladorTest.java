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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import ec.edu.uce.camello.cuentas.dominio.Rol;
import ec.edu.uce.camello.eventos.PublicadorDeOutbox;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class PostulacionControladorTest extends PruebaPostulacionesBase {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private WebApplicationContext contexto;

    @Autowired
    private PublicadorDeOutbox publicador;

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
    void postularGuardaLaAfinidadDeEseMomento() throws Exception {
        postular(sesionDeDani, OFERTA_CAFE)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("ENVIADA"))
                .andExpect(jsonPath("$.ofertaId").value(OFERTA_CAFE))
                .andExpect(jsonPath("$.afinidad.total").value(81))
                .andExpect(jsonPath("$.oferta.nombreNegocio").value("Cafetería Central"));

        // La afinidad cambia después en Emparejamiento, pero la guardada no se toca.
        evaluacion(DANI, OFERTA_CAFE, 12, 12, 6, 4, false, null);
        verEnviadas("").andExpect(jsonPath("$[0].afinidad.total").value(81));
        assertThat(eventosSalientes()).isZero();
    }

    @Test
    void noSePuedePostularDosVeces() throws Exception {
        postular(sesionDeDani, OFERTA_CAFE).andExpect(status().isCreated());

        esperarConflicto(postular(sesionDeDani, OFERTA_CAFE), "YA_POSTULASTE");
        assertThat(contar("SELECT count(*) FROM postulacion")).isEqualTo(1);
    }

    @Test
    void noSePuedePostularSiChoca() throws Exception {
        esperarConflicto(postular(sesionDeDani, OFERTA_UN_DIA), "CHOCA_CON_HORARIO")
                .andExpect(jsonPath("$.detail").value("Choca con Programación Web."));
        verEnviadas("").andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void noSePuedePostularAUnaCerradaNiAUnaQueNoExiste() throws Exception {
        esperarConflicto(postular(sesionDeDani, OFERTA_CERRADA), "OFERTA_CERRADA");
        postular(sesionDeDani, 999999999)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NO_EXISTE"));
    }

    @Test
    void sinPerfilNoSePuedePostular() throws Exception {
        String sinPerfil = sesion(SIN_PERFIL, Rol.ESTUDIANTE);

        esperarConflicto(postular(sinPerfil, OFERTA_CAFE), "PERFIL_INCOMPLETO")
                .andExpect(jsonPath("$.detail").value("Completa tu perfil para seguir."));
    }

    @Test
    void siOfertasNoRespondeAlPostularDevuelve503YSinCambios() throws Exception {
        OFERTAS.simularCaida("/v1/interno/ofertas/200");

        postular(sesionDeDani, OFERTA_CAFE)
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.codigo").value("SERVICIO_NO_DISPONIBLE"))
                .andExpect(jsonPath("$.title").value("Servicio no disponible"));
        assertThat(contar("SELECT count(*) FROM postulacion")).isZero();
    }

    @Test
    void siEmparejamientoNoRespondeAlPostularDevuelve503YSinCambios() throws Exception {
        EMPAREJAMIENTO.simularCaida("/v1/interno/emparejamiento/evaluaciones");

        postular(sesionDeDani, OFERTA_CAFE)
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.codigo").value("SERVICIO_NO_DISPONIBLE"));
        assertThat(contar("SELECT count(*) FROM postulacion")).isZero();
    }

    @Test
    void lasRecibidasVanDeMayorAMenorAfinidadYSinDatosPrivados() throws Exception {
        postular(sesionDeAna, OFERTA_CAFE).andExpect(status().isCreated());
        postular(sesionDeDani, OFERTA_CAFE).andExpect(status().isCreated());

        verRecibidas(sesionDelNegocio)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].postulante.nombre").value(contains("Dani Paredes", "Ana Vaca")))
                .andExpect(jsonPath("$[0].postulante.carrera").value("Sistemas de Información"))
                .andExpect(jsonPath("$[0].postulante.nota.promedio").isEmpty())
                .andExpect(jsonPath("$[0].postulante.nota.cantidad").value(0))
                .andExpect(content().string(not(containsString("Calle de Prueba"))))
                .andExpect(content().string(not(containsString("uce.edu.ec"))))
                .andExpect(content().string(not(containsString("2004-05-10"))));
    }

    @Test
    void aceptarCreaElTrabajoYEncolaPostulacionAceptada() throws Exception {
        long postulacion = postularDani();

        decidir(sesionDelNegocio, postulacion, "ACEPTADA")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ACEPTADA"));

        assertThat(contar("SELECT count(*) FROM trabajo")).isEqualTo(1);
        assertThat(contar("SELECT count(*) FROM oferta_aceptada")).isEqualTo(1);
        long trabajoId = jdbcTemplate.queryForObject("SELECT id FROM trabajo", Long.class);

        JsonNode evento = unicoEventoPendiente("PostulacionAceptada", "postulacion.aceptada");
        assertThat(evento.path("version").asInt()).isEqualTo(1);
        assertThat(evento.path("ocurridoEn").asString()).isNotBlank();
        JsonNode datos = evento.path("datos");
        assertThat(datos.path("postulacionId").asLong()).isEqualTo(postulacion);
        assertThat(datos.path("ofertaId").asLong()).isEqualTo(OFERTA_CAFE);
        assertThat(datos.path("estudianteId").asLong()).isEqualTo(DANI);
        assertThat(datos.path("trabajoId").asLong()).isEqualTo(trabajoId);
        assertThat(datos.path("tituloOferta").asString()).isEqualTo("Página web de la cafetería");
        assertThat(datos.path("turno").path("tipo").asString()).isEqualTo("SEMANAL");
        assertThat(datos.path("turno").path("desde").asString()).isEqualTo("14:00");
        assertThat(datos.path("categoria").asString()).isEqualTo("PAGINAS_WEB");

        verEnviadas("?estado=ACEPTADA").andExpect(jsonPath("$.length()").value(1));
        verEnviadas("?estado=ENVIADA").andExpect(jsonPath("$.length()").value(0));

        // Todavía no se publicó: lo hace el publicador de la bandeja de salida.
        assertThat(mensajeria.envios()).isEmpty();
        publicador.publicarPendientes();
        assertThat(mensajeria.envios()).hasSize(1);
        assertThat(mensajeria.envios().getFirst().routingKey()).isEqualTo("postulacion.aceptada");
        assertThat(eventosSalientesPendientes()).isZero();
    }

    @Test
    void siOfertasNoRespondeAlAceptarDevuelve503YSinCambiosHastaQueVuelva() throws Exception {
        long postulacion = postularDani();
        OFERTAS.simularCaida("/v1/interno/ofertas/200");

        decidir(sesionDelNegocio, postulacion, "ACEPTADA")
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.codigo").value("SERVICIO_NO_DISPONIBLE"));

        assertThat(estadoDe(postulacion)).isEqualTo("ENVIADA");
        assertThat(contar("SELECT count(*) FROM trabajo")).isZero();
        assertThat(contar("SELECT count(*) FROM oferta_aceptada")).isZero();
        assertThat(eventosSalientes()).isZero();

        // Cuando Ofertas vuelve, la misma aceptación termina bien y sin duplicados.
        OFERTAS.responder("/v1/interno/ofertas/200", OFERTA_CAFE_JSON);
        OFERTAS.limpiar();
        registrarOfertaCafe();
        decidir(sesionDelNegocio, postulacion, "ACEPTADA").andExpect(status().isOk());

        assertThat(estadoDe(postulacion)).isEqualTo("ACEPTADA");
        assertThat(contar("SELECT count(*) FROM trabajo")).isEqualTo(1);
        assertThat(contar("SELECT count(*) FROM oferta_aceptada")).isEqualTo(1);
        assertThat(eventosSalientes()).isEqualTo(1);
    }

    @Test
    void siCuentasNoRespondeAlAceptarDevuelve503YSinCambios() throws Exception {
        long postulacion = postularDani();
        CUENTAS.simularCaida("/v1/interno/estudiantes/10/postulante");

        decidir(sesionDelNegocio, postulacion, "ACEPTADA")
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.codigo").value("SERVICIO_NO_DISPONIBLE"));

        assertThat(estadoDe(postulacion)).isEqualTo("ENVIADA");
        assertThat(contar("SELECT count(*) FROM trabajo")).isZero();
        assertThat(contar("SELECT count(*) FROM oferta_aceptada")).isZero();
        assertThat(eventosSalientes()).isZero();
    }

    @Test
    void soloSePuedeAceptarAUnaPersona() throws Exception {
        long deDani = postularDani();
        postular(sesionDeAna, OFERTA_CAFE).andExpect(status().isCreated());
        long deAna = jdbcTemplate.queryForObject(
                "SELECT id FROM postulacion WHERE estudiante_id = ?", Long.class, ANA);

        decidir(sesionDelNegocio, deDani, "ACEPTADA").andExpect(status().isOk());

        esperarConflicto(decidir(sesionDelNegocio, deAna, "ACEPTADA"), "OFERTA_CERRADA")
                .andExpect(jsonPath("$.detail").value("Ya elegiste a otra persona."));
        assertThat(estadoDe(deAna)).isEqualTo("ENVIADA");
        assertThat(contar("SELECT count(*) FROM trabajo")).isEqualTo(1);
        assertThat(eventosSalientes()).isEqualTo(1);
    }

    @Test
    void alAceptarVuelveARevisarElHorarioSinDecirConQueChoca() throws Exception {
        long postulacion = postularDani();
        evaluacion(DANI, OFERTA_CAFE, 40, 21, 14, 6, true, "Redes de Computadoras");

        esperarConflicto(decidir(sesionDelNegocio, postulacion, "ACEPTADA"), "CHOCA_CON_HORARIO")
                .andExpect(jsonPath("$.detail").value("Este estudiante ya no tiene libre ese horario."))
                .andExpect(content().string(not(containsString("Redes de Computadoras"))));
        assertThat(estadoDe(postulacion)).isEqualTo("ENVIADA");
        assertThat(contar("SELECT count(*) FROM trabajo")).isZero();
        assertThat(contar("SELECT count(*) FROM oferta_aceptada")).isZero();
        assertThat(eventosSalientes()).isZero();
    }

    @Test
    void conRabbitCaidoSeRechazaOtraAceptacionDelMismoEstudianteEnElMismoHorario() throws Exception {
        postular(sesionDeDani, OFERTA_CAFE).andExpect(status().isCreated());
        postular(sesionDeDani, OFERTA_CAFE_OTRA).andExpect(status().isCreated());
        long deCafe = postulacionDeDani(OFERTA_CAFE);
        long deOtra = postulacionDeDani(OFERTA_CAFE_OTRA);

        // RabbitMQ caído: el evento de la primera aceptación no llega a Emparejamiento,
        // que sigue respondiendo que el horario está libre.
        mensajeria.simularCaida(true);
        decidir(sesionDelNegocio, deCafe, "ACEPTADA").andExpect(status().isOk());
        publicador.publicarPendientes();
        assertThat(mensajeria.envios()).isEmpty();
        assertThat(eventosSalientesPendientes()).isEqualTo(1);

        esperarConflicto(decidir(sesionDeOtroNegocio, deOtra, "ACEPTADA"), "CHOCA_CON_HORARIO")
                .andExpect(jsonPath("$.detail").value("Este estudiante ya no tiene libre ese horario."))
                .andExpect(content().string(not(containsString("Panadería del Parque"))));
        assertThat(estadoDe(deOtra)).isEqualTo("ENVIADA");
        assertThat(contar("SELECT count(*) FROM trabajo")).isEqualTo(1);
        assertThat(contar("SELECT count(*) FROM oferta_aceptada")).isEqualTo(1);
        assertThat(contar("SELECT count(*) FROM horario_aceptado")).isEqualTo(1);
        assertThat(eventosSalientes()).isEqualTo(1);

        // Al deshacer la primera, el horario local queda libre y la segunda sí se acepta.
        decidir(sesionDelNegocio, deCafe, "ENVIADA").andExpect(status().isOk());
        decidir(sesionDeOtroNegocio, deOtra, "ACEPTADA").andExpect(status().isOk());
        assertThat(estadoDe(deOtra)).isEqualTo("ACEPTADA");
        assertThat(contar("SELECT count(*) FROM trabajo")).isEqualTo(1);
        assertThat(contar("SELECT count(*) FROM horario_aceptado")).isEqualTo(1);
    }

    @Test
    void deshacerLaEleccionBorraElTrabajoYEncolaEleccionDeshecha() throws Exception {
        long postulacion = postularDani();
        decidir(sesionDelNegocio, postulacion, "ACEPTADA").andExpect(status().isOk());
        long trabajoId = jdbcTemplate.queryForObject("SELECT id FROM trabajo", Long.class);

        decidir(sesionDelNegocio, postulacion, "ENVIADA")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ENVIADA"));

        assertThat(contar("SELECT count(*) FROM trabajo")).isZero();
        assertThat(contar("SELECT count(*) FROM oferta_aceptada")).isZero();
        JsonNode deshecha = eventoPendiente("EleccionDeshecha");
        assertThat(deshecha.path("datos").path("postulacionId").asLong()).isEqualTo(postulacion);
        assertThat(deshecha.path("datos").path("trabajoId").asLong()).isEqualTo(trabajoId);
        assertThat(deshecha.path("datos").path("estudianteId").asLong()).isEqualTo(DANI);
        assertThat(deshecha.path("datos").path("ofertaId").asLong()).isEqualTo(OFERTA_CAFE);

        // Se puede volver a aceptar y se crea un trabajo nuevo.
        decidir(sesionDelNegocio, postulacion, "ACEPTADA").andExpect(status().isOk());
        assertThat(contar("SELECT count(*) FROM trabajo")).isEqualTo(1);
        assertThat(eventosSalientes()).isEqualTo(3);
    }

    @Test
    void noSeDeshaceSiElTrabajoYaEmpezo() throws Exception {
        long postulacion = postularDani();
        decidir(sesionDelNegocio, postulacion, "ACEPTADA").andExpect(status().isOk());
        jdbcTemplate.update("""
                UPDATE trabajo SET estado = 'EN_CURSO', iniciado_en = now()
                """);

        esperarConflicto(decidir(sesionDelNegocio, postulacion, "ENVIADA"), "CAMBIO_NO_PERMITIDO")
                .andExpect(jsonPath("$.detail").value("El trabajo ya empezó."));
        assertThat(estadoDe(postulacion)).isEqualTo("ACEPTADA");
        assertThat(eventosSalientes()).isEqualTo(1);
    }

    @Test
    void rechazarNoCierraLaOfertaYDespuesHayQueDeshacer() throws Exception {
        long postulacion = postularDani();

        decidir(sesionDelNegocio, postulacion, "RECHAZADA").andExpect(status().isOk());
        assertThat(contar("SELECT count(*) FROM trabajo")).isZero();
        assertThat(contar("SELECT count(*) FROM oferta_aceptada")).isZero();
        assertThat(eventosSalientes()).isZero();

        esperarConflicto(decidir(sesionDelNegocio, postulacion, "ACEPTADA"), "CAMBIO_NO_PERMITIDO");
        decidir(sesionDelNegocio, postulacion, "ENVIADA").andExpect(status().isOk());
        decidir(sesionDelNegocio, postulacion, "ACEPTADA").andExpect(status().isOk());
        assertThat(estadoDe(postulacion)).isEqualTo("ACEPTADA");
    }

    @Test
    void soloElDuenoDeLaOfertaVeYDecide() throws Exception {
        long postulacion = postularDani();

        verRecibidas(sesionDeOtroNegocio)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("SIN_PERMISO"));
        decidir(sesionDeOtroNegocio, postulacion, "ACEPTADA")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("SIN_PERMISO"));
        decidir(sesionDeDani, postulacion, "ACEPTADA").andExpect(status().isForbidden());
        postular(sesionDelNegocio, OFERTA_CAFE).andExpect(status().isForbidden());
    }

    @Test
    void exigeSesion() throws Exception {
        mockMvc.perform(post("/postulaciones").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ofertaId\": 200}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("SIN_SESION"));
    }

    @Test
    void explicaLosDatosQueFaltan() throws Exception {
        mockMvc.perform(post("/postulaciones").header(HttpHeaders.AUTHORIZATION, sesionDeDani)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[0].campo").value("ofertaId"));
        mockMvc.perform(get("/postulaciones/recibidas").header(HttpHeaders.AUTHORIZATION, sesionDelNegocio))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[0].campo").value("ofertaId"));
        verEnviadas("?estado=OTRO").andExpect(status().isBadRequest());
        decidir(sesionDelNegocio, 1, "OTRO").andExpect(status().isBadRequest());
    }

    private void registrarOfertaCafe() {
        OFERTAS.responder("/v1/interno/ofertas/200", OFERTA_CAFE_JSON);
    }

    private long postularDani() throws Exception {
        postular(sesionDeDani, OFERTA_CAFE).andExpect(status().isCreated());
        return jdbcTemplate.queryForObject(
                "SELECT id FROM postulacion WHERE estudiante_id = ?", Long.class, DANI);
    }

    private long postulacionDeDani(long ofertaId) {
        return jdbcTemplate.queryForObject(
                "SELECT id FROM postulacion WHERE estudiante_id = ? AND oferta_id = ?",
                Long.class, DANI, ofertaId);
    }

    private ResultActions postular(String sesion, long ofertaId) throws Exception {
        return mockMvc.perform(post("/postulaciones")
                .header(HttpHeaders.AUTHORIZATION, sesion)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"ofertaId\": " + ofertaId + "}"));
    }

    private ResultActions decidir(String sesion, long postulacionId, String estado) throws Exception {
        return mockMvc.perform(put("/postulaciones/{id}/estado", postulacionId)
                .header(HttpHeaders.AUTHORIZATION, sesion)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"estado\": \"" + estado + "\"}"));
    }

    private ResultActions verEnviadas(String consulta) throws Exception {
        return mockMvc.perform(get("/postulaciones/enviadas" + consulta)
                .header(HttpHeaders.AUTHORIZATION, sesionDeDani));
    }

    private ResultActions verRecibidas(String sesion) throws Exception {
        return mockMvc.perform(get("/postulaciones/recibidas")
                .param("ofertaId", String.valueOf(OFERTA_CAFE))
                .header(HttpHeaders.AUTHORIZATION, sesion));
    }

    private static ResultActions esperarConflicto(ResultActions respuesta, String codigo) throws Exception {
        return respuesta.andExpect(status().isConflict()).andExpect(jsonPath("$.codigo").value(codigo));
    }

    private int contar(String consulta) {
        Integer total = jdbcTemplate.queryForObject(consulta, Integer.class);
        return total == null ? 0 : total;
    }

    private String estadoDe(long postulacionId) {
        return jdbcTemplate.queryForObject(
                "SELECT estado FROM postulacion WHERE id = ?", String.class, postulacionId);
    }

    private int eventosSalientes() {
        return contar("SELECT count(*) FROM evento_saliente");
    }

    private int eventosSalientesPendientes() {
        return contar("SELECT count(*) FROM evento_saliente WHERE enviado_en IS NULL");
    }

    private JsonNode unicoEventoPendiente(String tipo, String routingKey) {
        assertThat(contar("SELECT count(*) FROM evento_saliente WHERE tipo = '" + tipo + "'")).isEqualTo(1);
        String llave = jdbcTemplate.queryForObject(
                "SELECT routing_key FROM evento_saliente WHERE tipo = ?", String.class, tipo);
        assertThat(llave).isEqualTo(routingKey);
        return eventoPendiente(tipo);
    }

    private JsonNode eventoPendiente(String tipo) {
        List<String> cuerpos = jdbcTemplate.queryForList(
                "SELECT cuerpo FROM evento_saliente WHERE tipo = ? ORDER BY creado_en, id",
                String.class, tipo);
        List<JsonNode> eventos = cuerpos.stream().map(cuerpo -> JSON.readTree(cuerpo)).toList();
        assertThat(eventos).hasSize(1);
        JsonNode evento = eventos.getFirst();
        assertThat(evento.path("tipo").asString()).isEqualTo(tipo);
        assertThat(evento.path("id").asString()).isNotBlank();
        return evento;
    }
}
