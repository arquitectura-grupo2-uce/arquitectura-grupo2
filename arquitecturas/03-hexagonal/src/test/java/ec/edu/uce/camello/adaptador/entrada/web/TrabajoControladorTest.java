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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import ec.edu.uce.camello.aplicacion.postulaciones.puerto.entrada.ConsultarPostulaciones;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.entrada.DecidirPostulacion;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.entrada.Postular;
import ec.edu.uce.camello.dominio.cuentas.Rol;
import ec.edu.uce.camello.dominio.postulaciones.EstadoDePostulacion;
import ec.edu.uce.pruebas.PruebaConDatos;

class TrabajoControladorTest extends PruebaConDatos {

    @Autowired
    private Postular postular;

    @Autowired
    private ConsultarPostulaciones consultarPostulaciones;

    @Autowired
    private DecidirPostulacion decidirPostulacion;

    private long dani;
    private long negocio;
    private long trabajo;
    private String sesionDeDani;
    private String sesionDelNegocio;

    @BeforeEach
    void prepararUnTrabajoAceptado() {
        dani = crearADani();
        negocio = crearNegocio("Librería El Portal", "La Gasca");
        sesionDeDani = sesionDe(dani, Rol.ESTUDIANTE);
        sesionDelNegocio = sesionDe(negocio, Rol.EMPLEADOR);
        trabajo = contratar(crearOferta(negocio, "Soporte técnico en una librería", "SOPORTE_TECNICO",
                "LUNES", "14:00", "18:00", "Computadoras"));
    }

    @Test
    void losDosVenElTrabajoConLaDireccionExacta() throws Exception {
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
    void listaDelMasNuevoAlMasAntiguoYFiltraPorEstado() throws Exception {
        long segundo = contratar(crearOferta(negocio, "Página web de la librería", "PAGINAS_WEB",
                "MARTES", "14:00", "18:00", "Páginas web"));
        avanzar(segundo, "EN_CURSO").andExpect(status().isOk());

        ver("/trabajos", sesionDeDani).andExpect(jsonPath("$[*].id").value(contains((int) segundo, (int) trabajo)));
        ver("/trabajos?estado=EN_CURSO", sesionDeDani).andExpect(jsonPath("$[*].id").value(contains((int) segundo)));
    }

    @Test
    void terminarLiberaElHorarioYSumaExperiencia() throws Exception {
        avanzar(trabajo, "EN_CURSO").andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("EN_CURSO"))
                .andExpect(jsonPath("$.puedoCalificar").value(true));
        avanzar(trabajo, "TERMINADO").andExpect(status().isOk());

        assertThat(jdbcTemplate.queryForObject("""
                SELECT cantidad FROM experiencia WHERE estudiante_id = ? AND categoria = 'SOPORTE_TECNICO'
                """, Integer.class, dani)).isEqualTo(2);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM bloque_ocupado WHERE estudiante_id = ?", Integer.class, dani)).isZero();
        esperarConflicto(avanzar(trabajo, "EN_CURSO"), "CAMBIO_NO_PERMITIDO");
    }

    @Test
    void unTrabajoDeUnSoloDiaTerminaDirectoYSeCalificaEnSuMes() throws Exception {
        long deUnDia = contratar(crearOfertaDeUnDia(negocio, "Inventario de fin de año", "INVENTARIO",
                "2026-12-30", "08:00", "12:00", "Excel"));
        esperarConflicto(avanzar(deUnDia, "EN_CURSO"), "CAMBIO_NO_PERMITIDO");
        esperarConflicto(calificar(deUnDia, sesionDeDani, "{\"nota\": 5}"), "TRABAJO_SIN_EMPEZAR");

        avanzar(deUnDia, "TERMINADO").andExpect(status().isOk());

        calificar(deUnDia, sesionDeDani, "{\"nota\": 5}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.periodo").value("2026-12"));
    }

    @Test
    void laNotaDelOtroSeVeSoloCuandoCalificanLosDos() throws Exception {
        avanzar(trabajo, "EN_CURSO");
        calificar(trabajo, sesionDelNegocio, """
                {"nota": 4, "etiquetas": ["RESUELVE_SOLO", "FUE_PUNTUAL"], "comentario": "Dejó todo funcionando."}
                """).andExpect(status().isCreated()).andExpect(jsonPath("$.visible").value(false));

        ver("/trabajos/" + trabajo + "/calificaciones", sesionDeDani)
                .andExpect(content().string(not(containsString("Dejó todo funcionando."))));
        ver("/calificaciones?cuentaId=" + dani, sesionDeDani).andExpect(jsonPath("$.length()").value(0));

        calificar(trabajo, sesionDeDani, "{\"nota\": 5, \"etiquetas\": [\"PAGO_A_TIEMPO\"]}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.visible").value(true))
                .andExpect(jsonPath("$.mia.autor").value("Dani Paredes, Sistemas de Información"))
                .andExpect(jsonPath("$.mia.comentario").doesNotExist())
                .andExpect(jsonPath("$.delOtro.autor").value("Librería El Portal"))
                .andExpect(jsonPath("$.delOtro.nota").value(4));
        ver("/calificaciones?cuentaId=" + dani, sesionDelNegocio)
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].comentario").value("Dejó todo funcionando."))
                .andExpect(jsonPath("$[0].tituloDelTrabajo").value("Soporte técnico en una librería"));
        ver("/calificaciones?cuentaId=" + negocio, sesionDeDani)
                .andExpect(jsonPath("$[0].nota").value(5));
        assertThat(consultarPostulaciones.listarRecibidas(negocio, ofertaDelTrabajo())
                .getFirst().postulante().nota())
                .satisfies(nota -> {
                    assertThat(nota.promedio()).isEqualByComparingTo("4.0");
                    assertThat(nota.cantidad()).isEqualTo(1);
                });
    }

    @Test
    void noSePuedeCalificarAntesNiDosVeces() throws Exception {
        esperarConflicto(calificar(trabajo, sesionDeDani, "{\"nota\": 5}"), "TRABAJO_SIN_EMPEZAR");
        avanzar(trabajo, "EN_CURSO");
        calificar(trabajo, sesionDeDani, "{\"nota\": 5}").andExpect(status().isCreated());

        esperarConflicto(calificar(trabajo, sesionDeDani, "{\"nota\": 1}"), "YA_CALIFICASTE");
        ver("/trabajos", sesionDeDani).andExpect(jsonPath("$[0].puedoCalificar").value(false));
        ver("/trabajos", sesionDelNegocio).andExpect(jsonPath("$[0].puedoCalificar").value(true));
    }

    @Test
    void soloParticipanElEstudianteYElNegocio() throws Exception {
        avanzar(trabajo, "EN_CURSO");
        long ana = crearCuenta(Rol.ESTUDIANTE, "Ana Vaca");
        String otroEstudiante = sesionDe(ana, Rol.ESTUDIANTE);
        String otroNegocio = sesionDe(crearNegocio("Papelería Norte", "La Gasca"), Rol.EMPLEADOR);

        for (String sesion : new String[] {otroEstudiante, otroNegocio}) {
            calificar(trabajo, sesion, "{\"nota\": 5}").andExpect(status().isForbidden());
            ver("/trabajos/" + trabajo + "/calificaciones", sesion).andExpect(status().isForbidden());
        }
        cambiarEstado(trabajo, otroNegocio, "TERMINADO").andExpect(status().isForbidden());
        cambiarEstado(trabajo, sesionDeDani, "TERMINADO").andExpect(status().isForbidden());
    }

    @Test
    void revisaLaNotaLasEtiquetasYElComentario() throws Exception {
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
        avanzar(trabajo, "EN_CURSO");

        calificar(trabajo, sesionDeDani,
                "{\"nota\": 5, \"comentario\": \"Dejó todo\\u0000 funcionando.\"}")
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
        ver("/calificaciones?cuentaId=999999999", sesionDeDani).andExpect(status().isNotFound());
    }

    private long contratar(long ofertaId) {
        long postulacion = postular.postular(dani, ofertaId).id();
        decidirPostulacion.decidir(negocio, postulacion, EstadoDePostulacion.ACEPTADA);
        return jdbcTemplate.queryForObject(
                "SELECT id FROM trabajo WHERE postulacion_id = ?", Long.class, postulacion);
    }

    private long ofertaDelTrabajo() {
        return jdbcTemplate.queryForObject("""
                SELECT p.oferta_id FROM trabajo t JOIN postulacion p ON p.id = t.postulacion_id WHERE t.id = ?
                """, Long.class, trabajo);
    }

    private ResultActions ver(String ruta, String sesion) throws Exception {
        return mockMvc.perform(get(ruta).header("Authorization", sesion));
    }

    private ResultActions avanzar(long trabajoId, String estado) throws Exception {
        return cambiarEstado(trabajoId, sesionDelNegocio, estado);
    }

    private ResultActions cambiarEstado(long trabajoId, String sesion, String estado) throws Exception {
        return mockMvc.perform(put("/trabajos/{id}/estado", trabajoId).header("Authorization", sesion)
                .contentType(MediaType.APPLICATION_JSON).content("{\"estado\": \"" + estado + "\"}"));
    }

    private ResultActions calificar(long trabajoId, String sesion, String cuerpo) throws Exception {
        return mockMvc.perform(post("/trabajos/{id}/calificaciones", trabajoId).header("Authorization", sesion)
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private static void esperarConflicto(ResultActions respuesta, String codigo) throws Exception {
        respuesta.andExpect(status().isConflict()).andExpect(jsonPath("$.codigo").value(codigo));
    }

    private static void esperarCampo(ResultActions respuesta, String campo) throws Exception {
        respuesta.andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos[0].campo").value(campo));
    }
}
