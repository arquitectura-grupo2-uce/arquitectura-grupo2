package ec.edu.uce.camello.cuentas;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.sql.PreparedStatement;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.stream.Stream;

import org.springframework.jdbc.core.PreparedStatementCreator;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

import javax.imageio.ImageIO;

import ec.edu.uce.camello.cuentas.dominio.Rol;
import ec.edu.uce.camello.cuentas.seguridad.TokensDeSesion;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import ec.edu.uce.pruebas.ConfiguracionDeCuentasDePrueba;
import ec.edu.uce.pruebas.ConfiguracionDeCuentasDePrueba.RelojDePrueba;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Apoyo común de las pruebas HTTP de cuentas y sesiones contra H2 en modo PostgreSQL. */
abstract class IntegracionDeCuentasBase {

    protected static final Path BANDEJA = Path.of("target", "correo-de-prueba", "bandeja.log");
    protected static final Path FOTOS = Path.of("target", "fotos-de-prueba");
    protected static final Instant INICIO = ConfiguracionDeCuentasDePrueba.INICIO;
    protected static final JsonMapper JSON = JsonMapper.builder().build();
    protected static final byte[] FOTO_PNG = imagenDePrueba("png");
    protected static final byte[] FOTO_JPG = imagenDePrueba("jpg");

    @Autowired
    protected WebApplicationContext contexto;

    @Autowired
    protected JdbcTemplate jdbc;

    @Autowired
    protected RelojDePrueba reloj;

    protected MockMvc mockMvc;

    @BeforeEach
    void prepararApoyo() throws IOException {
        reloj.fijar(INICIO);
        Files.deleteIfExists(BANDEJA);
        mockMvc = MockMvcBuilders.webAppContextSetup(contexto).build();
    }

    protected static byte[] imagenDePrueba(String formato) {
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

    protected static String nuevoCorreoEstudiante() {
        return "est-" + UUID.randomUUID().toString().substring(0, 8) + "@uce.edu.ec";
    }

    protected static String nuevoCorreoEmpleador() {
        return "emp-" + UUID.randomUUID().toString().substring(0, 8) + "@ejemplo.com";
    }

    protected static MockMultipartHttpServletRequestBuilder registro(
            String rol, String nombre, String correo, String aceptaTerminos,
            String nombreDeFoto, String tipoDeFoto, byte[] contenidoDeFoto) {
        MockMultipartHttpServletRequestBuilder peticion = multipart("/cuentas");
        if (rol != null) {
            peticion.param("rol", rol);
        }
        if (nombre != null) {
            peticion.param("nombre", nombre);
        }
        if (correo != null) {
            peticion.param("correo", correo);
        }
        if (aceptaTerminos != null) {
            peticion.param("aceptaTerminos", aceptaTerminos);
        }
        if (contenidoDeFoto != null) {
            peticion.file(new MockMultipartFile("foto", nombreDeFoto, tipoDeFoto, contenidoDeFoto));
        }
        return peticion;
    }

    protected long registrarEstudiante(String correo) throws Exception {
        String cuerpo = mockMvc.perform(registro(
                        "ESTUDIANTE", "Ana Pérez", correo, "true",
                        "foto.png", "image/png", FOTO_PNG))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return JSON.readTree(cuerpo).get("id").asLong();
    }

    protected long registrarEmpleador(String correo) throws Exception {
        String cuerpo = mockMvc.perform(registro(
                        "EMPLEADOR", "Café Central", correo, "true",
                        "foto.jpg", "image/jpeg", FOTO_JPG))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return JSON.readTree(cuerpo).get("id").asLong();
    }

    protected void pedirCodigo(String correo) throws Exception {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("correo", correo);
        mockMvc.perform(post("/codigos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(cuerpo)))
                .andExpect(status().isAccepted());
    }

    protected SesionDePrueba iniciarSesion(String correo, String codigo) throws Exception {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("correo", correo);
        cuerpo.put("codigo", codigo);
        String respuesta = mockMvc.perform(post("/sesiones")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(cuerpo)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return leerSesion(JSON.readTree(respuesta));
    }

    protected SesionDePrueba renovar(String tokenDeRenovacion) throws Exception {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("tokenDeRenovacion", tokenDeRenovacion);
        String respuesta = mockMvc.perform(post("/sesiones/renovacion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(cuerpo)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return leerSesion(JSON.readTree(respuesta));
    }

    protected static SesionDePrueba leerSesion(JsonNode nodo) {
        JsonNode cuenta = nodo.get("cuenta");
        return new SesionDePrueba(
                nodo.get("token").asString(),
                Instant.parse(nodo.get("venceEn").asString()),
                nodo.get("tokenDeRenovacion").asString(),
                cuenta.get("id").asLong(),
                cuenta.get("rol").asString(),
                cuenta.get("nombre").asString(),
                cuenta.get("correo").asString(),
                cuenta.get("correoVerificado").asBoolean(),
                nodo.get("perfilCompleto").asBoolean());
    }

    protected static String pedirJson(String correo) {
        return "{\"correo\":\"" + correo + "\"}";
    }

    protected static String bearer(String token) {
        return "Bearer " + token;
    }

    protected static String leerUltimoCodigo(String correo) throws IOException {
        String contenido = contenidoDeBandeja();
        Matcher coincidencia = Pattern.compile(
                        "Para: " + Pattern.quote(correo)
                                + "\\RAsunto: [^\\r\\n]*\\R\\R[^\\r\\n]*?es (\\d{4})\\.")
                .matcher(contenido);
        String codigo = null;
        while (coincidencia.find()) {
            codigo = coincidencia.group(1);
        }
        if (codigo == null) {
            throw new AssertionError("No se encontró un código para " + correo + " en " + BANDEJA
                    + ":\n" + contenido);
        }
        return codigo;
    }

    protected static int contarCorreos(String correo) throws IOException {
        String contenido = contenidoDeBandeja();
        Matcher coincidencia = Pattern.compile(
                        "^Para: " + Pattern.quote(correo) + "\\R", Pattern.MULTILINE)
                .matcher(contenido);
        int total = 0;
        while (coincidencia.find()) {
            total++;
        }
        return total;
    }

    protected static String contenidoDeBandeja() throws IOException {
        return Files.exists(BANDEJA)
                ? Files.readString(BANDEJA, StandardCharsets.UTF_8)
                : "";
    }

    protected static int contarFotos() {
        if (!Files.exists(FOTOS)) {
            return 0;
        }
        try (Stream<Path> archivos = Files.list(FOTOS)) {
            return (int) archivos.filter(Files::isRegularFile).count();
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    protected long idDeCuenta(String correo) {
        Long id = jdbc.queryForObject(
                "SELECT id FROM cuenta WHERE lower(correo) = lower(?)", Long.class, correo);
        return id == null ? 0L : id;
    }

    protected Instant instante(String consulta, Object... argumentos) {
        return jdbc.queryForObject(consulta, (fila, numero) -> {
            java.time.OffsetDateTime valor = fila.getObject(1, java.time.OffsetDateTime.class);
            return valor == null ? null : valor.toInstant();
        }, argumentos);
    }

    protected int contarCuentas(String correo) {
        Integer total = jdbc.queryForObject(
                "SELECT count(*) FROM cuenta WHERE lower(correo) = lower(?)", Integer.class, correo);
        return total == null ? 0 : total;
    }

    @Autowired
    private TokensDeSesion tokens;

    protected long crearCuenta(Rol rol, String nombre) {
        KeyHolder holder = new GeneratedKeyHolder();
        jdbc.update((PreparedStatementCreator) con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO cuenta (rol, nombre, correo, correo_verificado, foto_url)
                    VALUES (?, ?, ?, true, '/fotos/prueba.png')""", new String[] {"id"});
            ps.setString(1, rol.name());
            ps.setString(2, nombre);
            ps.setString(3, UUID.randomUUID() + "@uce.edu.ec");
            return ps;
        }, holder);
        long cuentaId = (Long) holder.getKeys().get("id");
        String tabla = rol == Rol.ESTUDIANTE ? "estudiante" : "negocio";
        jdbc.update("INSERT INTO " + tabla + " (cuenta_id) VALUES (?)", cuentaId);
        return cuentaId;
    }

    /** Devuelve la cabecera Authorization de una sesión abierta para esa cuenta. */
    protected String sesionDe(long cuentaId, Rol rol) {
        Instant ahora = reloj.instant();
        KeyHolder holder = new GeneratedKeyHolder();
        jdbc.update((PreparedStatementCreator) con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO sesion (cuenta_id, token_renovacion_hash, creada_en, vence_en)
                    VALUES (?, ?, ?, ?)""", new String[] {"id"});
            ps.setLong(1, cuentaId);
            ps.setString(2, "placeholder:" + UUID.randomUUID());
            ps.setObject(3, OffsetDateTime.ofInstant(ahora, ZoneOffset.UTC));
            ps.setObject(4, OffsetDateTime.ofInstant(ahora.plusSeconds(3600), ZoneOffset.UTC));
            return ps;
        }, holder);
        long sesionId = (Long) holder.getKeys().get("id");
        return "Bearer " + tokens.emitirAcceso(cuentaId, sesionId, rol, ahora).token();
    }

    protected record SesionDePrueba(
            String token,
            Instant venceEn,
            String tokenDeRenovacion,
            long cuentaId,
            String rol,
            String nombre,
            String correo,
            boolean correoVerificado,
            boolean perfilCompleto) {
    }
}
