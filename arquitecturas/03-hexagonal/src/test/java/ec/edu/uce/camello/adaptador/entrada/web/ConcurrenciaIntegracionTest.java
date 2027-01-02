package ec.edu.uce.camello.adaptador.entrada.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;

import ec.edu.uce.camello.dominio.cuentas.Rol;
import ec.edu.uce.pruebas.PruebaConDatos;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class ConcurrenciaIntegracionTest extends PruebaConDatos {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Path BANDEJA = Path.of("target", "correo-de-prueba", "bandeja.log");

    @Test
    void dosPostulacionesSimultaneasDelMismoEstudianteALaMismaOfertaSoloDejanUna() throws Exception {
        long dani = crearADani();
        long negocio = crearNegocio("Cafetería Central", "La Gasca");
        long oferta = crearOferta(negocio, "Página web", "PAGINAS_WEB",
                "MARTES", "14:00", "18:00", "Páginas web");
        String sesionDani = sesionDe(dani, Rol.ESTUDIANTE);

        List<MvcResult> resultados = ejecutarEnParalelo(
                () -> mockMvc.perform(post("/postulaciones")
                                .header("Authorization", sesionDani)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"ofertaId\": " + oferta + "}"))
                        .andReturn(),
                () -> mockMvc.perform(post("/postulaciones")
                                .header("Authorization", sesionDani)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"ofertaId\": " + oferta + "}"))
                        .andReturn());

        List<Integer> estados = resultados.stream().map(r -> r.getResponse().getStatus()).sorted().toList();
        assertThat(estados).containsExactly(201, 409);

        MvcResult fallo = resultados.stream()
                .filter(r -> r.getResponse().getStatus() == 409)
                .findFirst().orElseThrow();
        assertThat(JSON.readTree(fallo.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .get("codigo").asString()).isEqualTo("YA_POSTULASTE");
        assertThat(jdbcPostulaciones.queryForObject(
                "SELECT count(*) FROM postulacion WHERE oferta_id = ? AND estudiante_id = ?",
                Integer.class, oferta, dani)).isEqualTo(1);
    }

    @Test
    void dosAceptacionesSimultaneasDelMismoEstudianteSoloDejanUna() throws Exception {
        long dani = crearADani();
        long negocio1 = crearNegocio("Cafetería Central", "La Gasca");
        long negocio2 = crearNegocio("Librería El Portal", "La Floresta");
        long oferta1 = crearOferta(negocio1, "Página web", "PAGINAS_WEB",
                "MARTES", "14:00", "18:00", "Páginas web");
        long oferta2 = crearOferta(negocio2, "Soporte técnico", "SOPORTE_TECNICO",
                "MARTES", "15:00", "17:00", "Computadoras");

        String sesionDani = sesionDe(dani, Rol.ESTUDIANTE);
        String sesionNegocio1 = sesionDe(negocio1, Rol.EMPLEADOR);
        String sesionNegocio2 = sesionDe(negocio2, Rol.EMPLEADOR);

        long p1 = postular(sesionDani, oferta1);
        long p2 = postular(sesionDani, oferta2);

        List<MvcResult> resultados = ejecutarEnParalelo(
                () -> mockMvc.perform(put("/postulaciones/{id}/estado", p1)
                                .header("Authorization", sesionNegocio1)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"estado\": \"ACEPTADA\"}"))
                        .andReturn(),
                () -> mockMvc.perform(put("/postulaciones/{id}/estado", p2)
                                .header("Authorization", sesionNegocio2)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"estado\": \"ACEPTADA\"}"))
                        .andReturn());

        List<Integer> estados = resultados.stream().map(r -> r.getResponse().getStatus()).sorted().toList();
        assertThat(estados).containsExactly(200, 409);

        MvcResult fallo = resultados.stream()
                .filter(r -> r.getResponse().getStatus() == 409)
                .findFirst().orElseThrow();
        assertThat(JSON.readTree(fallo.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .get("codigo").asString()).isEqualTo("CHOCA_CON_HORARIO");

        assertThat(jdbcPostulaciones.queryForObject("SELECT count(*) FROM trabajo", Integer.class))
                .isEqualTo(1);
        assertThat(jdbcPostulaciones.queryForObject("SELECT count(*) FROM horario_aceptado", Integer.class))
                .isEqualTo(1);
    }

    @Test
    void dosAceptacionesSimultaneasDeLaMismaOfertaSoloDejanUna() throws Exception {
        long dani = crearADani();
        long ana = crearCuenta(Rol.ESTUDIANTE, "Ana Vaca");
        completarPerfil(ana, List.of("Páginas web"));
        long negocio = crearNegocio("Cafetería Central", "La Gasca");
        long oferta = crearOferta(negocio, "Página web", "PAGINAS_WEB",
                "MARTES", "14:00", "18:00", "Páginas web");

        long pDani = postular(sesionDe(dani, Rol.ESTUDIANTE), oferta);
        long pAna = postular(sesionDe(ana, Rol.ESTUDIANTE), oferta);
        String sesionNegocio = sesionDe(negocio, Rol.EMPLEADOR);

        List<MvcResult> resultados = ejecutarEnParalelo(
                () -> mockMvc.perform(put("/postulaciones/{id}/estado", pDani)
                                .header("Authorization", sesionNegocio)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"estado\": \"ACEPTADA\"}"))
                        .andReturn(),
                () -> mockMvc.perform(put("/postulaciones/{id}/estado", pAna)
                                .header("Authorization", sesionNegocio)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"estado\": \"ACEPTADA\"}"))
                        .andReturn());

        List<Integer> estados = resultados.stream().map(r -> r.getResponse().getStatus()).sorted().toList();
        assertThat(estados).containsExactly(200, 409);

        MvcResult fallo = resultados.stream()
                .filter(r -> r.getResponse().getStatus() == 409)
                .findFirst().orElseThrow();
        assertThat(JSON.readTree(fallo.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .get("codigo").asString()).isEqualTo("OFERTA_CERRADA");

        assertThat(jdbcPostulaciones.queryForObject(
                "SELECT count(*) FROM postulacion WHERE oferta_id = ? AND estado = 'ACEPTADA'",
                Integer.class, oferta)).isEqualTo(1);
    }

    @Test
    void usoSimultaneoDelMismoCodigoSoloAbreUnaSesion() throws Exception {
        Files.deleteIfExists(BANDEJA);
        String correo = "conc-" + UUID.randomUUID().toString().substring(0, 8) + "@uce.edu.ec";
        mockMvc.perform(multipart("/cuentas")
                        .file(new MockMultipartFile("foto", "foto.png", "image/png", png()))
                        .param("rol", "ESTUDIANTE")
                        .param("nombre", "Ana Pérez")
                        .param("correo", correo)
                        .param("aceptaTerminos", "true"))
                .andExpect(status().isCreated());
        String codigo = ultimoCodigo(correo);
        String cuerpo = "{\"correo\":\"" + correo + "\",\"codigo\":\"" + codigo + "\"}";

        List<MvcResult> resultados = ejecutarEnParalelo(
                () -> mockMvc.perform(post("/sesiones")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(cuerpo))
                        .andReturn(),
                () -> mockMvc.perform(post("/sesiones")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(cuerpo))
                        .andReturn());

        List<Integer> estados = resultados.stream().map(r -> r.getResponse().getStatus()).sorted().toList();
        assertThat(estados).containsExactly(201, 401);

        MvcResult fallo = resultados.stream()
                .filter(r -> r.getResponse().getStatus() == 401)
                .findFirst().orElseThrow();
        assertThat(JSON.readTree(fallo.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .get("codigo").asString()).isEqualTo("CODIGO_INVALIDO");
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM sesion", Integer.class)).isEqualTo(1);
    }

    @Test
    void renovacionSimultaneaDelMismoTokenCierraLaSesionYRechazaUna() throws Exception {
        Files.deleteIfExists(BANDEJA);
        String correo = "ren-" + UUID.randomUUID().toString().substring(0, 8) + "@uce.edu.ec";
        mockMvc.perform(multipart("/cuentas")
                        .file(new MockMultipartFile("foto", "foto.png", "image/png", png()))
                        .param("rol", "ESTUDIANTE")
                        .param("nombre", "Ana Pérez")
                        .param("correo", correo)
                        .param("aceptaTerminos", "true"))
                .andExpect(status().isCreated());
        String codigo = ultimoCodigo(correo);

        MvcResult login = mockMvc.perform(post("/sesiones")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"" + correo + "\",\"codigo\":\"" + codigo + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String tokenRenovacion = JSON.readTree(
                login.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .get("tokenDeRenovacion").asString();
        String cuerpo = "{\"tokenDeRenovacion\":\"" + tokenRenovacion + "\"}";

        List<MvcResult> resultados = ejecutarEnParalelo(
                () -> mockMvc.perform(post("/sesiones/renovacion")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(cuerpo))
                        .andReturn(),
                () -> mockMvc.perform(post("/sesiones/renovacion")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(cuerpo))
                        .andReturn());

        List<Integer> estados = resultados.stream().map(r -> r.getResponse().getStatus()).sorted().toList();
        assertThat(estados).containsExactly(201, 401);

        MvcResult exito = resultados.stream()
                .filter(r -> r.getResponse().getStatus() == 201)
                .findFirst().orElseThrow();
        JsonNode sesionNueva = JSON.readTree(exito.getResponse().getContentAsString(StandardCharsets.UTF_8));
        String nuevoTokenAcceso = sesionNueva.get("token").asString();

        // Como el segundo intento reutilizó un token ya rotado, la sesión quedó cerrada y rechaza acceso.
        mockMvc.perform(get("/estudiantes/yo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + nuevoTokenAcceso))
                .andExpect(status().isUnauthorized());
    }

    private long postular(String sesion, long ofertaId) throws Exception {
        MvcResult resultado = mockMvc.perform(post("/postulaciones")
                        .header("Authorization", sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ofertaId\": " + ofertaId + "}"))
                .andExpect(status().isCreated())
                .andReturn();
        return JSON.readTree(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .get("id").asLong();
    }

    @SafeVarargs
    private static <T> List<T> ejecutarEnParalelo(Callable<T>... tareas) throws Exception {
        CountDownLatch listas = new CountDownLatch(tareas.length);
        CountDownLatch arrancar = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(tareas.length);
        try {
            List<Future<T>> futuros = new ArrayList<>();
            for (Callable<T> tarea : tareas) {
                futuros.add(pool.submit(() -> {
                    listas.countDown();
                    arrancar.await();
                    return tarea.call();
                }));
            }
            listas.await();
            arrancar.countDown();
            List<T> resultados = new ArrayList<>();
            for (Future<T> futuro : futuros) {
                resultados.add(futuro.get());
            }
            return resultados;
        } finally {
            pool.shutdownNow();
        }
    }

    private static String ultimoCodigo(String correo) throws Exception {
        String contenido = Files.readString(BANDEJA, StandardCharsets.UTF_8);
        Matcher coincidencia = Pattern.compile(
                "Para: " + Pattern.quote(correo) + "\\RAsunto: [^\\r\\n]*\\R\\R[^\\r\\n]*?es (\\d{4})\\.")
                .matcher(contenido);
        String codigo = null;
        while (coincidencia.find()) {
            codigo = coincidencia.group(1);
        }
        if (codigo == null) {
            throw new AssertionError("No se encontró código para " + correo);
        }
        return codigo;
    }

    private static byte[] png() throws Exception {
        BufferedImage imagen = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        ImageIO.write(imagen, "png", salida);
        return salida.toByteArray();
    }
}
