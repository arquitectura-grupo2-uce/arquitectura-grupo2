package ec.edu.uce.camello.ofertas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

import ec.edu.uce.camello.CamelloApplication;
import ec.edu.uce.camello.cuentas.dominio.Rol;
import ec.edu.uce.pruebas.PruebaConDatos;
import tools.jackson.databind.json.JsonMapper;

/** CAM-28: publicar ofertas, ver las propias, subir o cambiar la foto y cerrar la oferta. */
@SpringBootTest(
        classes = CamelloApplication.class,
        properties = {
                "camello.cuentas.directorio-fotos=target/fotos-de-prueba",
                "camello.correo.archivo=target/correo-de-prueba/bandeja.log"
        })
class OfertaControladorIntegracionTest extends PruebaConDatos {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Path FOTOS = Path.of("target", "fotos-de-prueba");
    private static final byte[] FOTO_PNG = imagen("png");
    private static final byte[] FOTO_JPG = imagen("jpg");
    private static final Pattern FOTO_URL = Pattern.compile("^/fotos/[0-9a-f\\-]{36}\\.(png|jpg)$");

    @Test
    void publicaUnaOfertaSemanalSinFotoYGuardaHabilidadesYTareasEnOrden() throws Exception {
        long negocio = crearNegocio("Librería El Portal", "La Floresta");
        String sesion = sesionDe(negocio, Rol.EMPLEADOR);
        Map<String, Object> cuerpo = ofertaValida();
        cuerpo.put("titulo", "  Soporte técnico en una librería  ");
        cuerpo.put("descripcion", "  Revisar las computadoras y la red del local.  ");
        cuerpo.put("tareas", List.of(" Limpiar los equipos ", "Revisar la red"));
        cuerpo.put("habilidades", List.of(" Computadoras ", "Redes"));

        MvcResult resultado = mockMvc.perform(post("/ofertas")
                        .header("Authorization", sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(cuerpo)))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.estado").value("PUBLICADA"))
                .andExpect(jsonPath("$.negocioId").value((int) negocio))
                .andExpect(jsonPath("$.nombreNegocio").value("Librería El Portal"))
                .andExpect(jsonPath("$.barrio").value("La Floresta"))
                .andExpect(jsonPath("$.titulo").value("Soporte técnico en una librería"))
                .andExpect(jsonPath("$.descripcion").value("Revisar las computadoras y la red del local."))
                .andExpect(jsonPath("$.tareas").value(contains("Limpiar los equipos", "Revisar la red")))
                .andExpect(jsonPath("$.categoria").value("SOPORTE_TECNICO"))
                .andExpect(jsonPath("$.habilidades").value(contains("Computadoras", "Redes")))
                .andExpect(jsonPath("$.turno.tipo").value("SEMANAL"))
                .andExpect(jsonPath("$.turno.dia").value("MARTES"))
                .andExpect(jsonPath("$.turno.desde").value("14:00"))
                .andExpect(jsonPath("$.turno.hasta").value("18:00"))
                .andExpect(jsonPath("$.turno.fecha").doesNotExist())
                .andExpect(jsonPath("$.pagoPorDia").value(15.0))
                .andExpect(jsonPath("$.pagoMensualEstimado").value(60.0))
                .andExpect(jsonPath("$.formaDePago").value("EFECTIVO"))
                .andExpect(jsonPath("$.fotoUrl").value(nullValue()))
                .andExpect(jsonPath("$.publicadaEn").isNotEmpty())
                .andReturn();

        long ofertaId = JSON.readTree(
                resultado.getResponse().getContentAsString(StandardCharsets.UTF_8)).get("id").asLong();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM ofertas.oferta WHERE negocio_id = ?", Integer.class, negocio)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForList(
                "SELECT habilidad FROM ofertas.oferta_habilidad WHERE oferta_id = ? ORDER BY orden",
                String.class, ofertaId)).containsExactly("Computadoras", "Redes");
        assertThat(jdbcTemplate.queryForList(
                "SELECT descripcion FROM ofertas.oferta_tarea WHERE oferta_id = ? ORDER BY orden",
                String.class, ofertaId)).containsExactly("Limpiar los equipos", "Revisar la red");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT foto_url FROM ofertas.oferta WHERE id = ?", String.class, ofertaId)).isNull();
    }

    @Test
    void publicaUnaOfertaDeUnSoloDiaSinPagoMensualYSinTareas() throws Exception {
        long negocio = crearNegocio("Cafetería Central", "La Gasca");
        String sesion = sesionDe(negocio, Rol.EMPLEADOR);
        String fecha = LocalDate.now().plusDays(5).toString();
        Map<String, Object> cuerpo = ofertaValida();
        cuerpo.remove("tareas");
        cuerpo.put("categoria", "PAGINAS_WEB");
        cuerpo.put("habilidades", List.of("Páginas web"));
        cuerpo.put("turno", turnoUnico(fecha));
        cuerpo.put("pagoPorDia", new BigDecimal("12.50"));
        cuerpo.put("formaDePago", "TRANSFERENCIA");

        mockMvc.perform(post("/ofertas")
                        .header("Authorization", sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(cuerpo)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("PUBLICADA"))
                .andExpect(jsonPath("$.turno.tipo").value("UNICO"))
                .andExpect(jsonPath("$.turno.fecha").value(fecha))
                .andExpect(jsonPath("$.turno.dia").doesNotExist())
                .andExpect(jsonPath("$.turno.desde").value("14:00"))
                .andExpect(jsonPath("$.turno.hasta").value("16:00"))
                .andExpect(jsonPath("$.tareas").isEmpty())
                .andExpect(jsonPath("$.pagoPorDia").value(12.5))
                .andExpect(jsonPath("$.pagoMensualEstimado").value(nullValue()))
                .andExpect(jsonPath("$.fotoUrl").value(nullValue()));
    }

    @Test
    void noPublicaSiElPerfilDelNegocioEstaIncompleto() throws Exception {
        long sinPerfil = crearCuenta(Rol.EMPLEADOR, "Raúl Mena");
        String sesion = sesionDe(sinPerfil, Rol.EMPLEADOR);

        mockMvc.perform(post("/ofertas")
                        .header("Authorization", sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(ofertaValida())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("PERFIL_INCOMPLETO"))
                .andExpect(jsonPath("$.title").value("Perfil incompleto"))
                .andExpect(jsonPath("$.detail").value("Completa tu perfil para seguir."));

        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM ofertas.oferta WHERE negocio_id = ?", Integer.class, sinPerfil)).isZero();
    }

    @Test
    void rechazaDatosInvalidosConSusCamposYNoGuardaNada() throws Exception {
        long negocio = crearNegocio("Librería El Portal", "La Floresta");
        String sesion = sesionDe(negocio, Rol.EMPLEADOR);
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("titulo", "abc");
        cuerpo.put("descripcion", "corta");
        cuerpo.put("tareas", List.of("1", "2", "3", "4", "5", "6", "7"));
        cuerpo.put("categoria", "NO_EXISTE");
        cuerpo.put("habilidades", List.of("Excel", " excel "));
        cuerpo.put("turno", Map.of(
                "tipo", "SEMANAL", "dia", "FESTIVO", "desde", "18:00", "hasta", "14:00"));
        cuerpo.put("pagoPorDia", 0);
        cuerpo.put("formaDePago", "TARJETA");

        mockMvc.perform(post("/ofertas")
                        .header("Authorization", sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(cuerpo)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.campos[*].campo").value(containsInAnyOrder(
                        "titulo", "descripcion", "tareas", "categoria", "habilidades",
                        "turno.dia", "turno.hasta", "pagoPorDia", "formaDePago")));

        mockMvc.perform(post("/ofertas")
                        .header("Authorization", sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.campos[*].campo").value(containsInAnyOrder(
                        "titulo", "descripcion", "categoria", "habilidades",
                        "turno", "pagoPorDia", "formaDePago")));

        Map<String, Object> conFechaPasada = ofertaValida();
        conFechaPasada.put("turno", turnoUnico(LocalDate.now().minusDays(5).toString()));
        mockMvc.perform(post("/ofertas")
                        .header("Authorization", sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(conFechaPasada)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[*].campo").value(contains("turno.fecha")));

        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM ofertas.oferta WHERE negocio_id = ?", Integer.class, negocio)).isZero();
    }

    @Test
    void rechazaElCaracterNuloEnLosTextosLibresYNoGuardaLaOferta() throws Exception {
        long negocio = crearNegocio("Librería El Portal", "La Floresta");
        String sesion = sesionDe(negocio, Rol.EMPLEADOR);
        String nulo = "\0";
        Map<String, Object> conTitulo = ofertaValida();
        conTitulo.put("titulo", "Soporte" + nulo + " técnico en una librería");
        Map<String, Object> conDescripcion = ofertaValida();
        conDescripcion.put("descripcion", "Revisar las computadoras" + nulo + " y la red del local.");
        Map<String, Object> conTarea = ofertaValida();
        conTarea.put("tareas", List.of("Limpiar" + nulo + " los equipos"));
        Map<String, Object> conHabilidad = ofertaValida();
        conHabilidad.put("habilidades", List.of("Computa" + nulo + "doras"));

        Map<String, Map<String, Object>> casos = new LinkedHashMap<>();
        casos.put("titulo", conTitulo);
        casos.put("descripcion", conDescripcion);
        casos.put("tareas", conTarea);
        casos.put("habilidades", conHabilidad);
        for (Map.Entry<String, Map<String, Object>> caso : casos.entrySet()) {
            mockMvc.perform(post("/ofertas")
                            .header("Authorization", sesion)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(JSON.writeValueAsString(caso.getValue())))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                    .andExpect(jsonPath("$.campos[0].campo").value(caso.getKey()))
                    .andExpect(jsonPath("$.campos[0].mensaje")
                            .value("El texto contiene un carácter no permitido."));
        }
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM ofertas.oferta WHERE negocio_id = ?", Integer.class, negocio)).isZero();
    }

    @Test
    void exigeSesionDeEmpleadorRealParaPublicarYListar() throws Exception {
        long negocio = crearNegocio("Librería El Portal", "La Floresta");
        String sesionEmpleador = sesionDe(negocio, Rol.EMPLEADOR);
        long estudiante = crearCuenta(Rol.ESTUDIANTE, "Ana Pérez");
        String sesionEstudiante = sesionDe(estudiante, Rol.ESTUDIANTE);
        String sesionForjada = sesionDe(estudiante, Rol.EMPLEADOR);

        mockMvc.perform(post("/ofertas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(ofertaValida())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("SIN_SESION"));
        mockMvc.perform(get("/ofertas/mias"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("SIN_SESION"));

        for (String sesion : List.of(sesionEstudiante, sesionForjada)) {
            mockMvc.perform(post("/ofertas")
                            .header("Authorization", sesion)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(JSON.writeValueAsString(ofertaValida())))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.codigo").value("SIN_PERMISO"));
            mockMvc.perform(get("/ofertas/mias").header("Authorization", sesion))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.codigo").value("SIN_PERMISO"));
        }

        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM ofertas.oferta WHERE negocio_id IN (?, ?)",
                Integer.class, negocio, estudiante)).isZero();
        mockMvc.perform(get("/ofertas/mias").header("Authorization", sesionEmpleador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void listaMisOfertasDeLaMasNuevaALaMasAntiguaConLaCerradaYPaginadas() throws Exception {
        long negocio = crearNegocio("Librería El Portal", "La Floresta");
        String sesion = sesionDe(negocio, Rol.EMPLEADOR);
        long primera = publicar(sesion, ofertaValida());
        Map<String, Object> segunda = ofertaValida();
        segunda.put("titulo", "Inventario del local");
        segunda.put("categoria", "INVENTARIO");
        long idSegunda = publicar(sesion, segunda);
        Map<String, Object> tercera = ofertaValida();
        tercera.put("titulo", "Fotos para redes");
        tercera.put("categoria", "FOTO_Y_REDES");
        long idTercera = publicar(sesion, tercera);
        jdbcTemplate.update("UPDATE ofertas.oferta SET estado = 'CERRADA' WHERE id = ?", idSegunda);

        long otroNegocio = crearNegocio("Cafetería Central", "La Gasca");
        long deOtro = publicar(sesionDe(otroNegocio, Rol.EMPLEADOR), ofertaValida());

        mockMvc.perform(get("/ofertas/mias").header("Authorization", sesion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pagina").value(0))
                .andExpect(jsonPath("$.tamano").value(20))
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.elementos[*].id").value(contains(
                        (int) idTercera, (int) idSegunda, (int) primera)))
                .andExpect(jsonPath("$.elementos[1].estado").value("CERRADA"))
                .andExpect(jsonPath("$.elementos[0].estado").value("PUBLICADA"))
                .andExpect(jsonPath("$.elementos[0].nombreNegocio").value("Librería El Portal"))
                .andExpect(jsonPath("$.elementos[0].barrio").value("La Floresta"))
                .andExpect(jsonPath("$.elementos[*].id").value(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.hasItem((int) deOtro))));

        mockMvc.perform(get("/ofertas/mias").header("Authorization", sesion)
                        .param("pagina", "0").param("tamano", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pagina").value(0))
                .andExpect(jsonPath("$.tamano").value(2))
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.elementos[*].id").value(contains((int) idTercera, (int) idSegunda)));
        mockMvc.perform(get("/ofertas/mias").header("Authorization", sesion)
                        .param("pagina", "1").param("tamano", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pagina").value(1))
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.elementos[*].id").value(contains((int) primera)));
        mockMvc.perform(get("/ofertas/mias").header("Authorization", sesion)
                        .param("pagina", "2").param("tamano", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.elementos").isEmpty());

        mockMvc.perform(get("/ofertas/mias").header("Authorization", sesion).param("pagina", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.campos[*].campo").value(contains("pagina")));
        mockMvc.perform(get("/ofertas/mias").header("Authorization", sesion).param("tamano", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[*].campo").value(contains("tamano")));
        mockMvc.perform(get("/ofertas/mias").header("Authorization", sesion).param("tamano", "51"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[*].campo").value(contains("tamano")));
        mockMvc.perform(get("/ofertas/mias").header("Authorization", sesion).param("pagina", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[*].campo").value(contains("pagina")));

        long vacio = crearNegocio("Minimarket Sol", "Miraflores");
        mockMvc.perform(get("/ofertas/mias").header("Authorization", sesionDe(vacio, Rol.EMPLEADOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.elementos").isEmpty());
    }

    @Test
    void cualquierCuentaAutenticadaVeUnaOfertaAunqueEsteCerrada() throws Exception {
        long negocio = crearNegocio("Librería El Portal", "La Floresta");
        long oferta = publicar(sesionDe(negocio, Rol.EMPLEADOR), ofertaValida());
        long estudiante = crearCuenta(Rol.ESTUDIANTE, "Ana Pérez");
        String sesionEstudiante = sesionDe(estudiante, Rol.ESTUDIANTE);

        mockMvc.perform(get("/ofertas/{ofertaId}", oferta).header("Authorization", sesionEstudiante))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value((int) oferta))
                .andExpect(jsonPath("$.estado").value("PUBLICADA"))
                .andExpect(jsonPath("$.nombreNegocio").value("Librería El Portal"))
                .andExpect(jsonPath("$.barrio").value("La Floresta"))
                .andExpect(jsonPath("$.fotoUrl").value(nullValue()))
                .andExpect(jsonPath("$.turno.dia").value("MARTES"));

        jdbcTemplate.update("UPDATE ofertas.oferta SET estado = 'CERRADA' WHERE id = ?", oferta);
        mockMvc.perform(get("/ofertas/{ofertaId}", oferta).header("Authorization", sesionEstudiante))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("CERRADA"));

        mockMvc.perform(get("/ofertas/{ofertaId}", oferta))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("SIN_SESION"));
        mockMvc.perform(get("/ofertas/{ofertaId}", 999999999).header("Authorization", sesionEstudiante))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NO_EXISTE"));
    }

    @Test
    void soloElDuenoPoneOCambiaLaFotoYSeBorraLaAnterior() throws Exception {
        long negocio = crearNegocio("Librería El Portal", "La Floresta");
        String sesion = sesionDe(negocio, Rol.EMPLEADOR);
        long oferta = publicar(sesion, ofertaValida());
        long otroNegocio = crearNegocio("Cafetería Central", "La Gasca");
        String sesionOtro = sesionDe(otroNegocio, Rol.EMPLEADOR);
        long estudiante = crearCuenta(Rol.ESTUDIANTE, "Ana Pérez");
        String sesionForjada = sesionDe(estudiante, Rol.EMPLEADOR);

        MvcResult conPng = subirFoto(sesion, oferta, "foto.png", "image/png", FOTO_PNG)
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value((int) oferta))
                .andExpect(jsonPath("$.nombreNegocio").value("Librería El Portal"))
                .andExpect(jsonPath("$.estado").value("PUBLICADA"))
                .andReturn();
        String fotoPng = JSON.readTree(
                conPng.getResponse().getContentAsString(StandardCharsets.UTF_8)).get("fotoUrl").asString();
        assertThat(fotoPng).matches(FOTO_URL);
        assertThat(fotoPng).endsWith(".png");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT foto_url FROM ofertas.oferta WHERE id = ?", String.class, oferta)).isEqualTo(fotoPng);
        Path archivoPng = FOTOS.resolve(fotoPng.substring("/fotos/".length()));
        assertThat(archivoPng).exists().hasBinaryContent(FOTO_PNG);

        MvcResult conJpg = subirFoto(sesion, oferta, "cambiada.jpg", "image/jpeg", FOTO_JPG)
                .andExpect(status().isOk())
                .andReturn();
        String fotoJpg = JSON.readTree(
                conJpg.getResponse().getContentAsString(StandardCharsets.UTF_8)).get("fotoUrl").asString();
        assertThat(fotoJpg).matches(FOTO_URL);
        assertThat(fotoJpg).endsWith(".jpg");
        assertThat(fotoJpg).isNotEqualTo(fotoPng);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT foto_url FROM ofertas.oferta WHERE id = ?", String.class, oferta)).isEqualTo(fotoJpg);
        Path archivoJpg = FOTOS.resolve(fotoJpg.substring("/fotos/".length()));
        assertThat(archivoJpg).exists().hasBinaryContent(FOTO_JPG);
        assertThat(archivoPng).doesNotExist();

        mockMvc.perform(get(fotoJpg))
                .andExpect(status().isOk())
                .andExpect(content().bytes(FOTO_JPG));
        mockMvc.perform(get("/ofertas/{ofertaId}", oferta).header("Authorization", sesion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fotoUrl").value(fotoJpg));

        Files.deleteIfExists(archivoJpg);
    }

    @Test
    void rechazaCambiosDeFotoAjenosSinSesionODeOfertasQueNoExisten() throws Exception {
        long negocio = crearNegocio("Librería El Portal", "La Floresta");
        String sesion = sesionDe(negocio, Rol.EMPLEADOR);
        long oferta = publicar(sesion, ofertaValida());
        long otroNegocio = crearNegocio("Cafetería Central", "La Gasca");
        String sesionOtro = sesionDe(otroNegocio, Rol.EMPLEADOR);
        long estudiante = crearCuenta(Rol.ESTUDIANTE, "Ana Pérez");
        String sesionEstudiante = sesionDe(estudiante, Rol.ESTUDIANTE);
        String sesionForjada = sesionDe(estudiante, Rol.EMPLEADOR);

        int fotosAntes = contarFotos();

        subirFoto(null, oferta, "foto.png", "image/png", FOTO_PNG)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("SIN_SESION"));
        subirFoto(sesionEstudiante, oferta, "foto.png", "image/png", FOTO_PNG)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("SIN_PERMISO"));
        subirFoto(sesionForjada, oferta, "foto.png", "image/png", FOTO_PNG)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("SIN_PERMISO"));
        subirFoto(sesionOtro, oferta, "foto.png", "image/png", FOTO_PNG)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("SIN_PERMISO"));
        subirFoto(sesion, 999999999, "foto.png", "image/png", FOTO_PNG)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NO_EXISTE"));

        assertThat(jdbcTemplate.queryForObject(
                "SELECT foto_url FROM ofertas.oferta WHERE id = ?", String.class, oferta)).isNull();
        assertThat(contarFotos()).isEqualTo(fotosAntes);
    }

    @Test
    void rechazaArchivosQueNoSonImagenesOVacianOPesanDemasiado() throws Exception {
        long negocio = crearNegocio("Librería El Portal", "La Floresta");
        String sesion = sesionDe(negocio, Rol.EMPLEADOR);
        long oferta = publicar(sesion, ofertaValida());

        MvcResult inicial = subirFoto(sesion, oferta, "foto.png", "image/png", FOTO_PNG)
                .andExpect(status().isOk())
                .andReturn();
        String fotoInicial = JSON.readTree(
                inicial.getResponse().getContentAsString(StandardCharsets.UTF_8)).get("fotoUrl").asString();
        Path archivoInicial = FOTOS.resolve(fotoInicial.substring("/fotos/".length()));

        byte[] texto = "esto no es una imagen".getBytes(StandardCharsets.UTF_8);
        subirFoto(sesion, oferta, "falsa.png", "image/png", texto)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.campos[0].campo").value("foto"))
                .andExpect(jsonPath("$.campos[0].mensaje").value("La foto debe ser JPG o PNG."));
        subirFoto(sesion, oferta, "foto.pdf", "application/pdf", FOTO_PNG)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[0].campo").value("foto"))
                .andExpect(jsonPath("$.campos[0].mensaje").value("La foto debe ser JPG o PNG."));
        subirFoto(sesion, oferta, "vacia.png", "image/png", new byte[0])
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[0].campo").value("foto"))
                .andExpect(jsonPath("$.campos[0].mensaje").value("Sube una foto de la oferta."));

        byte[] pesada = new byte[(int) ReglasDeOferta.PESO_MAXIMO_FOTO + 1];
        subirFoto(sesion, oferta, "grande.png", "image/png", pesada)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[0].campo").value("foto"))
                .andExpect(jsonPath("$.campos[0].mensaje").value("La foto pesa más de 5 MB."));

        MockMultipartHttpServletRequestBuilder sinFoto = multipart("/ofertas/{ofertaId}/foto", oferta);
        sinFoto.with(peticion -> {
            peticion.setMethod("PUT");
            return peticion;
        });
        mockMvc.perform(sinFoto.header("Authorization", sesion))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[0].campo").value("foto"))
                .andExpect(jsonPath("$.campos[0].mensaje").value("Sube una foto de la oferta."));

        assertThat(jdbcTemplate.queryForObject(
                "SELECT foto_url FROM ofertas.oferta WHERE id = ?", String.class, oferta)).isEqualTo(fotoInicial);
        assertThat(archivoInicial).exists().hasBinaryContent(FOTO_PNG);
        Files.deleteIfExists(archivoInicial);
    }

    @Test
    void alAceptarUnaPostulacionLaOfertaSeCierraYDejaDeAparecerEnRecomendaciones() throws Exception {
        jdbcTemplate.update("UPDATE ofertas.oferta SET estado = 'CERRADA'");
        long negocio = crearNegocio("Librería El Portal", "La Floresta");
        String sesionNegocio = sesionDe(negocio, Rol.EMPLEADOR);
        long oferta = publicar(sesionNegocio, ofertaValida());
        long dani = crearADani();
        String sesionDani = sesionDe(dani, Rol.ESTUDIANTE);

        mockMvc.perform(get("/recomendaciones").header("Authorization", sesionDani))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.elementos[0].oferta.id").value((int) oferta));

        MvcResult postulacion = mockMvc.perform(post("/postulaciones")
                        .header("Authorization", sesionDani)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ofertaId\": " + oferta + "}"))
                .andExpect(status().isCreated())
                .andReturn();
        long postulacionId = JSON.readTree(
                postulacion.getResponse().getContentAsString(StandardCharsets.UTF_8)).get("id").asLong();

        mockMvc.perform(put("/postulaciones/{postulacionId}/estado", postulacionId)
                        .header("Authorization", sesionNegocio)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\": \"ACEPTADA\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ACEPTADA"));

        assertThat(jdbcTemplate.queryForObject(
                "SELECT estado FROM ofertas.oferta WHERE id = ?", String.class, oferta)).isEqualTo("CERRADA");
        mockMvc.perform(get("/recomendaciones").header("Authorization", sesionDani))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.elementos").isEmpty());
        mockMvc.perform(get("/ofertas/{ofertaId}", oferta).header("Authorization", sesionDani))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("CERRADA"));
        mockMvc.perform(get("/ofertas/mias").header("Authorization", sesionNegocio))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.elementos[0].estado").value("CERRADA"));
    }

    private long publicar(String sesion, Map<String, Object> cuerpo) throws Exception {
        MvcResult resultado = mockMvc.perform(post("/ofertas")
                        .header("Authorization", sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(cuerpo)))
                .andExpect(status().isCreated())
                .andReturn();
        return JSON.readTree(
                resultado.getResponse().getContentAsString(StandardCharsets.UTF_8)).get("id").asLong();
    }

    private ResultActions subirFoto(
            String sesion, long ofertaId, String nombre, String tipo, byte[] contenido) throws Exception {
        MockMultipartHttpServletRequestBuilder peticion = multipart("/ofertas/{ofertaId}/foto", ofertaId);
        peticion.with(pedido -> {
            pedido.setMethod("PUT");
            return pedido;
        });
        if (sesion != null) {
            peticion.header("Authorization", sesion);
        }
        if (contenido != null) {
            peticion.file(new MockMultipartFile("foto", nombre, tipo, contenido));
        }
        return mockMvc.perform(peticion);
    }

    private static Map<String, Object> ofertaValida() {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("titulo", "Soporte técnico en una librería");
        cuerpo.put("descripcion", "Revisar las computadoras y la red del local.");
        cuerpo.put("tareas", new ArrayList<>(List.of("Limpiar los equipos", "Revisar la red")));
        cuerpo.put("categoria", "SOPORTE_TECNICO");
        cuerpo.put("habilidades", new ArrayList<>(List.of("Computadoras", "Redes")));
        cuerpo.put("turno", new LinkedHashMap<>(Map.of(
                "tipo", "SEMANAL", "dia", "MARTES", "desde", "14:00", "hasta", "18:00")));
        cuerpo.put("pagoPorDia", new BigDecimal("15"));
        cuerpo.put("formaDePago", "EFECTIVO");
        return cuerpo;
    }

    private static Map<String, Object> turnoUnico(String fecha) {
        Map<String, Object> turno = new LinkedHashMap<>();
        turno.put("tipo", "UNICO");
        turno.put("fecha", fecha);
        turno.put("desde", "14:00");
        turno.put("hasta", "16:00");
        return turno;
    }

    private static int contarFotos() {
        if (!Files.exists(FOTOS)) {
            return 0;
        }
        try (var archivos = Files.list(FOTOS)) {
            return (int) archivos.filter(Files::isRegularFile).count();
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    private static byte[] imagen(String formato) {
        BufferedImage imagen = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        try (ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
            if (!ImageIO.write(imagen, formato, salida)) {
                throw new IllegalStateException("No se pudo crear la imagen de prueba: " + formato);
            }
            return salida.toByteArray();
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }
}
