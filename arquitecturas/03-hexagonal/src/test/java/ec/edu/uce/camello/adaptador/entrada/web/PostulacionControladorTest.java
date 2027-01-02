package ec.edu.uce.camello.adaptador.entrada.web;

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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import ec.edu.uce.camello.dominio.cuentas.Rol;
import ec.edu.uce.pruebas.PruebaConDatos;

class PostulacionControladorTest extends PruebaConDatos {

    private long dani;
    private long negocio;
    private long oferta;
    private String sesionDeDani;
    private String sesionDelNegocio;

    @BeforeEach
    void prepararUnaOferta() {
        dani = crearADani();
        ponerSector(dani, "Miraflores");
        agregarClase(dani, "MIERCOLES", "09:00", "11:00", "Programación Web");
        negocio = crearNegocio("Cafetería Central", "La Gasca");
        oferta = crearOferta(negocio, "Página web de la cafetería", "PAGINAS_WEB",
                "MARTES", "14:00", "18:00", "Páginas web");
        sesionDeDani = sesionDe(dani, Rol.ESTUDIANTE);
        sesionDelNegocio = sesionDe(negocio, Rol.EMPLEADOR);
    }

    @Test
    void postularGuardaLaAfinidadDeEseMomento() throws Exception {
        postular(sesionDeDani, oferta)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("ENVIADA"))
                .andExpect(jsonPath("$.ofertaId").value(oferta))
                .andExpect(jsonPath("$.afinidad.total").value(81))
                .andExpect(jsonPath("$.oferta.nombreNegocio").value("Cafetería Central"));

        jdbcTemplate.update("DELETE FROM estudiante_habilidad WHERE estudiante_id = ?", dani);
        verEnviadas("").andExpect(jsonPath("$[0].afinidad.total").value(81));
    }

    @Test
    void noSePuedePostularDosVeces() throws Exception {
        postular(sesionDeDani, oferta).andExpect(status().isCreated());

        esperarConflicto(postular(sesionDeDani, oferta), "YA_POSTULASTE");
    }

    @Test
    void noSePuedePostularSiChoca() throws Exception {
        long choca = crearOferta(negocio, "Inventario de la cafetería", "INVENTARIO",
                "MIERCOLES", "10:00", "13:00", "Excel");

        esperarConflicto(postular(sesionDeDani, choca), "CHOCA_CON_HORARIO")
                .andExpect(jsonPath("$.detail").value("Choca con Programación Web."));
        verEnviadas("").andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void noSePuedePostularAUnaCerradaNiAUnaQueNoExiste() throws Exception {
        long ana = crearCuenta(Rol.ESTUDIANTE, "Ana Vaca");
        completarPerfil(ana, List.of("Páginas web"));
        String sesionDeAna = sesionDe(ana, Rol.ESTUDIANTE);
        postular(sesionDeAna, oferta).andExpect(status().isCreated());
        long deAna = jdbcPostulaciones.queryForObject(
                "SELECT id FROM postulacion WHERE estudiante_id = ?", Long.class, ana);
        decidir(sesionDelNegocio, deAna, "ACEPTADA").andExpect(status().isOk());

        esperarConflicto(postular(sesionDeDani, oferta), "OFERTA_CERRADA");
        postular(sesionDeDani, 999999999)
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.codigo").value("NO_EXISTE"));
    }

    @Test
    void sinPerfilNoSePuedePostular() throws Exception {
        String sinPerfil = sesionDe(crearCuenta(Rol.ESTUDIANTE, "Sin Perfil"), Rol.ESTUDIANTE);

        esperarConflicto(postular(sinPerfil, oferta), "PERFIL_INCOMPLETO");
    }

    @Test
    void lasRecibidasVanDeMayorAMenorAfinidadYSinDatosPrivados() throws Exception {
        long ana = crearCuenta(Rol.ESTUDIANTE, "Ana Vaca");
        completarPerfil(ana, List.of("Audio", "Redes"));
        postular(sesionDe(ana, Rol.ESTUDIANTE), oferta).andExpect(status().isCreated());
        postular(sesionDeDani, oferta).andExpect(status().isCreated());

        verRecibidas(sesionDelNegocio)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].postulante.nombre").value(contains("Dani Paredes", "Ana Vaca")))
                .andExpect(jsonPath("$[0].postulante.carrera").value("Sistemas de Información"))
                .andExpect(jsonPath("$[0].postulante.nota.promedio").isEmpty())
                .andExpect(jsonPath("$[0].postulante.nota.cantidad").value(0))
                .andExpect(content().string(not(containsString("Miraflores"))))
                .andExpect(content().string(not(containsString("uce.edu.ec"))))
                .andExpect(content().string(not(containsString("Programación Web"))))
                .andExpect(content().string(not(containsString("2004-05-10"))));
    }

    @Test
    void aceptarCreaElTrabajoOcupaElHorarioYCierraLaOferta() throws Exception {
        long postulacion = postularDani();

        decidir(sesionDelNegocio, postulacion, "ACEPTADA")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ACEPTADA"));

        assertThat(contar("SELECT count(*) FROM trabajo WHERE postulacion_id = ?", postulacion)).isEqualTo(1);
        assertThat(contarBloquesOcupados(dani)).isEqualTo(1);
        assertThat(estadoDeLaOferta()).isEqualTo("CERRADA");
        verEnviadas("?estado=ACEPTADA").andExpect(jsonPath("$.length()").value(1));
        verEnviadas("?estado=ENVIADA").andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void soloSePuedeAceptarAUnaPersona() throws Exception {
        long ana = crearCuenta(Rol.ESTUDIANTE, "Ana Vaca");
        completarPerfil(ana, List.of("Audio", "Redes"));
        postular(sesionDe(ana, Rol.ESTUDIANTE), oferta);
        long deAna = jdbcPostulaciones.queryForObject(
                "SELECT id FROM postulacion WHERE estudiante_id = ?", Long.class, ana);
        decidir(sesionDelNegocio, postularDani(), "ACEPTADA").andExpect(status().isOk());

        esperarConflicto(decidir(sesionDelNegocio, deAna, "ACEPTADA"), "OFERTA_CERRADA");
    }

    @Test
    void alAceptarVuelveARevisarElHorarioSinContarConQueChoca() throws Exception {
        long postulacion = postularDani();
        agregarClase(dani, "MARTES", "15:00", "17:00", "Redes de Computadoras");

        esperarConflicto(decidir(sesionDelNegocio, postulacion, "ACEPTADA"), "CHOCA_CON_HORARIO")
                .andExpect(content().string(not(containsString("Redes de Computadoras"))));
        assertThat(estadoDeLaOferta()).isEqualTo("PUBLICADA");
        assertThat(contar("SELECT count(*) FROM trabajo WHERE postulacion_id = ?", postulacion)).isZero();
    }

    @Test
    void deshacerLaEleccionBorraElTrabajoYReabreLaOferta() throws Exception {
        long postulacion = postularDani();
        decidir(sesionDelNegocio, postulacion, "ACEPTADA").andExpect(status().isOk());

        decidir(sesionDelNegocio, postulacion, "ENVIADA").andExpect(status().isOk());

        assertThat(contar("SELECT count(*) FROM trabajo WHERE postulacion_id = ?", postulacion)).isZero();
        assertThat(contarBloquesOcupados(dani)).isZero();
        assertThat(estadoDeLaOferta()).isEqualTo("PUBLICADA");
    }

    @Test
    void noSeDeshaceSiElTrabajoYaEmpezo() throws Exception {
        long postulacion = postularDani();
        decidir(sesionDelNegocio, postulacion, "ACEPTADA").andExpect(status().isOk());
        jdbcPostulaciones.update("""
                UPDATE trabajo SET estado = 'EN_CURSO', iniciado_en = now() WHERE postulacion_id = ?
                """, postulacion);

        esperarConflicto(decidir(sesionDelNegocio, postulacion, "ENVIADA"), "CAMBIO_NO_PERMITIDO");
    }

    @Test
    void rechazarNoCierraLaOfertaYDespuesHayQueDeshacer() throws Exception {
        long postulacion = postularDani();

        decidir(sesionDelNegocio, postulacion, "RECHAZADA").andExpect(status().isOk());

        assertThat(estadoDeLaOferta()).isEqualTo("PUBLICADA");
        esperarConflicto(decidir(sesionDelNegocio, postulacion, "ACEPTADA"), "CAMBIO_NO_PERMITIDO");
        decidir(sesionDelNegocio, postulacion, "ENVIADA").andExpect(status().isOk());
    }

    @Test
    void soloElDuenoDeLaOfertaVeYDecide() throws Exception {
        long postulacion = postularDani();
        String otroNegocio = sesionDe(crearNegocio("Papelería Norte", "La Gasca"), Rol.EMPLEADOR);

        verRecibidas(otroNegocio)
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.codigo").value("SIN_PERMISO"));
        decidir(otroNegocio, postulacion, "ACEPTADA")
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.codigo").value("SIN_PERMISO"));
        decidir(sesionDeDani, postulacion, "ACEPTADA").andExpect(status().isForbidden());
        postular(sesionDelNegocio, oferta).andExpect(status().isForbidden());
    }

    @Test
    void explicaLosDatosQueFaltan() throws Exception {
        mockMvc.perform(post("/postulaciones").header("Authorization", sesionDeDani)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[0].campo").value("ofertaId"));
        mockMvc.perform(get("/postulaciones/recibidas").header("Authorization", sesionDelNegocio))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[0].campo").value("ofertaId"));
        verEnviadas("?estado=OTRO").andExpect(status().isBadRequest());
        decidir(sesionDelNegocio, postularDani(), "OTRO").andExpect(status().isBadRequest());
    }

    private long postularDani() throws Exception {
        postular(sesionDeDani, oferta).andExpect(status().isCreated());
        return jdbcPostulaciones.queryForObject(
                "SELECT id FROM postulacion WHERE estudiante_id = ?", Long.class, dani);
    }

    private ResultActions postular(String sesion, long ofertaId) throws Exception {
        return mockMvc.perform(post("/postulaciones").header("Authorization", sesion)
                .contentType(MediaType.APPLICATION_JSON).content("{\"ofertaId\": " + ofertaId + "}"));
    }

    private ResultActions decidir(String sesion, long postulacionId, String estado) throws Exception {
        return mockMvc.perform(put("/postulaciones/{id}/estado", postulacionId).header("Authorization", sesion)
                .contentType(MediaType.APPLICATION_JSON).content("{\"estado\": \"" + estado + "\"}"));
    }

    private ResultActions verEnviadas(String consulta) throws Exception {
        return mockMvc.perform(get("/postulaciones/enviadas" + consulta).header("Authorization", sesionDeDani));
    }

    private ResultActions verRecibidas(String sesion) throws Exception {
        return mockMvc.perform(get("/postulaciones/recibidas").param("ofertaId", String.valueOf(oferta))
                .header("Authorization", sesion));
    }

    private static ResultActions esperarConflicto(ResultActions respuesta, String codigo) throws Exception {
        return respuesta.andExpect(status().isConflict()).andExpect(jsonPath("$.codigo").value(codigo));
    }

    private int contar(String consulta, long id) {
        return jdbcPostulaciones.queryForObject(consulta, Integer.class, id);
    }

    private String estadoDeLaOferta() {
        return estadoDeOfertaEnBase(oferta);
    }
}
