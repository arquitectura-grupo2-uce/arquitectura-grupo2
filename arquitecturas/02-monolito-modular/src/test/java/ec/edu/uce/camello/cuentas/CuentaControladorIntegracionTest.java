package ec.edu.uce.camello.cuentas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.web.servlet.MvcResult;

import ec.edu.uce.camello.CamelloApplication;
import ec.edu.uce.pruebas.ConfiguracionDeCuentasDePrueba;
import tools.jackson.databind.JsonNode;

/** CAM-16: registro de cuentas, validación del correo institucional y envío de códigos. */
@ExtendWith(SpringExtension.class)
@SpringBootTest(
        classes = {CamelloApplication.class, ConfiguracionDeCuentasDePrueba.class},
        properties = {
                "camello.cuentas.directorio-fotos=target/fotos-de-prueba",
                "camello.correo.archivo=target/correo-de-prueba/bandeja.log"
        })
class CuentaControladorIntegracionTest extends IntegracionDeCuentasBase {

    @Test
    void registraUnEstudianteConCorreoInstitucionalYEnviaElCodigoAlCorreoDePrueba() throws Exception {
        String correoEscrito = "Est-" + UUID.randomUUID().toString().substring(0, 8) + "@UCE.EDU.EC";
        String correo = correoEscrito.toLowerCase(Locale.ROOT);
        int fotosAntes = contarFotos();

        String respuesta = mockMvc.perform(registro(
                        "ESTUDIANTE", "  Ana Pérez  ", correoEscrito, "true",
                        "foto.png", "image/png", FOTO_PNG))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        JsonNode cuerpo = JSON.readTree(respuesta);
        long id = cuerpo.get("id").asLong();
        assertThat(id).isPositive();
        assertThat(cuerpo.get("rol").asString()).isEqualTo("ESTUDIANTE");
        assertThat(cuerpo.get("nombre").asString()).isEqualTo("Ana Pérez");
        assertThat(cuerpo.get("correo").asString()).isEqualTo(correo);
        assertThat(cuerpo.get("correoVerificado").asBoolean()).isFalse();

        assertThat(contarFotos()).isEqualTo(fotosAntes + 1);
        assertThat(contarCorreos(correo)).isEqualTo(1);
        assertThat(leerUltimoCodigo(correo)).matches("\\d{4}");

        assertThat(jdbc.queryForObject(
                "SELECT rol FROM cuentas.cuenta WHERE id = ?", String.class, id)).isEqualTo("ESTUDIANTE");
        assertThat(jdbc.queryForObject(
                "SELECT nombre FROM cuentas.cuenta WHERE id = ?", String.class, id)).isEqualTo("Ana Pérez");
        assertThat(jdbc.queryForObject(
                "SELECT correo FROM cuentas.cuenta WHERE id = ?", String.class, id)).isEqualTo(correo);
        assertThat(jdbc.queryForObject(
                "SELECT correo_verificado FROM cuentas.cuenta WHERE id = ?", Boolean.class, id)).isFalse();
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM cuentas.estudiante WHERE cuenta_id = ?", Integer.class, id)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM cuentas.negocio WHERE cuenta_id = ?", Integer.class, id)).isZero();

        String fotoUrl = jdbc.queryForObject(
                "SELECT foto_url FROM cuentas.cuenta WHERE id = ?", String.class, id);
        assertThat(fotoUrl).matches("/fotos/[0-9a-f\\-]{36}\\.png");
        Path archivoFoto = FOTOS.resolve(fotoUrl.substring("/fotos/".length()));
        assertThat(archivoFoto).exists();
        mockMvc.perform(get(fotoUrl))
                .andExpect(status().isOk())
                .andExpect(content().bytes(FOTO_PNG));

        String codigo = leerUltimoCodigo(correo);
        assertThat(jdbc.queryForObject(
                "SELECT codigo_hash FROM cuentas.codigo_ingreso WHERE cuenta_id = ?", String.class, id))
                .matches("[0-9a-f]{64}")
                .isNotEqualTo(codigo);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM cuentas.codigo_ingreso WHERE cuenta_id = ?", Integer.class, id)).isEqualTo(1);
        assertThat(instante("SELECT creado_en FROM cuentas.codigo_ingreso WHERE cuenta_id = ?", id))
                .isEqualTo(INICIO);
        assertThat(instante("SELECT vence_en FROM cuentas.codigo_ingreso WHERE cuenta_id = ?", id))
                .isEqualTo(INICIO.plus(Duration.ofMinutes(10)));
        assertThat(jdbc.queryForObject(
                "SELECT intentos_fallidos FROM cuentas.codigo_ingreso WHERE cuenta_id = ?", Integer.class, id)).isZero();
        assertThat(instante("SELECT usado_en FROM cuentas.codigo_ingreso WHERE cuenta_id = ?", id)).isNull();
    }

    @Test
    void registraUnEmpleadorConCualquierCorreoYGuardaSuFotoJpg() throws Exception {
        String correo = nuevoCorreoEmpleador();
        int fotosAntes = contarFotos();

        mockMvc.perform(registro(
                        "empleador", "Café Central", correo, "TRUE",
                        "foto.jpg", "image/jpeg", FOTO_JPG))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rol").value("EMPLEADOR"))
                .andExpect(jsonPath("$.nombre").value("Café Central"))
                .andExpect(jsonPath("$.correo").value(correo))
                .andExpect(jsonPath("$.correoVerificado").value(false));

        long id = idDeCuenta(correo);
        assertThat(id).isPositive();
        assertThat(contarFotos()).isEqualTo(fotosAntes + 1);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM cuentas.negocio WHERE cuenta_id = ?", Integer.class, id)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM cuentas.estudiante WHERE cuenta_id = ?", Integer.class, id)).isZero();
        assertThat(jdbc.queryForObject(
                "SELECT foto_url FROM cuentas.cuenta WHERE id = ?", String.class, id)).endsWith(".jpg");
        assertThat(contarCorreos(correo)).isEqualTo(1);
        assertThat(leerUltimoCodigo(correo)).matches("\\d{4}");
    }

    @Test
    void unEstudianteConOtroCorreoNoPuedeRegistrarse() throws Exception {
        String correo = "est-" + UUID.randomUUID().toString().substring(0, 8) + "@gmail.com";
        int fotosAntes = contarFotos();

        MvcResult resultado = mockMvc.perform(registro(
                        "ESTUDIANTE", "Ana Pérez", correo, "true",
                        "foto.png", "image/png", FOTO_PNG))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("about:blank"))
                .andExpect(jsonPath("$.title").value("Datos inválidos"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail").value("Revisa los campos marcados."))
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andReturn();

        JsonNode cuerpo = JSON.readTree(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(cuerpo.get("campos")).hasSize(1);
        assertThat(cuerpo.get("campos").get(0).get("campo").asString()).isEqualTo("correo");
        assertThat(cuerpo.get("campos").get(0).get("mensaje").asString()).isEqualTo("Usa tu correo @uce.edu.ec");

        assertThat(contarCuentas(correo)).isZero();
        assertThat(contarFotos()).isEqualTo(fotosAntes);
        assertThat(contarCorreos(correo)).isZero();
    }

    @Test
    void rechazaUnFormularioVacioEIndicaTodosLosCampos() throws Exception {
        int fotosAntes = contarFotos();

        MvcResult resultado = mockMvc.perform(registro(null, null, null, null, null, null, null))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andReturn();

        JsonNode cuerpo = JSON.readTree(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(cuerpo.get("campos")).hasSize(5);
        assertThat(cuerpo.get("campos").get(0).get("campo").asString()).isEqualTo("rol");
        assertThat(cuerpo.get("campos").get(0).get("mensaje").asString())
                .isEqualTo("Elige si eres estudiante o empleador.");
        assertThat(cuerpo.get("campos").get(1).get("mensaje").asString())
                .isEqualTo("Escribe tu nombre y apellido.");
        assertThat(cuerpo.get("campos").get(2).get("mensaje").asString())
                .isEqualTo("Escribe tu correo.");
        assertThat(cuerpo.get("campos").get(3).get("mensaje").asString())
                .isEqualTo("Acepta los términos para continuar.");
        assertThat(cuerpo.get("campos").get(4).get("mensaje").asString())
                .isEqualTo("Sube una foto tuya.");
        assertThat(contarFotos()).isEqualTo(fotosAntes);
    }

    @Test
    void marcaCadaCampoInvalidoConSuMensaje() throws Exception {
        MvcResult resultado = mockMvc.perform(registro(
                        "ESTUDIANTE", "A", "correo-malo", "false",
                        "foto.gif", "image/gif", FOTO_PNG))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andReturn();

        JsonNode campos = JSON.readTree(
                resultado.getResponse().getContentAsString(StandardCharsets.UTF_8)).get("campos");
        assertThat(campos).hasSize(4);
        assertThat(campos.get(0).get("campo").asString()).isEqualTo("nombre");
        assertThat(campos.get(0).get("mensaje").asString()).isEqualTo("Escribe tu nombre y apellido.");
        assertThat(campos.get(1).get("campo").asString()).isEqualTo("correo");
        assertThat(campos.get(1).get("mensaje").asString()).isEqualTo("Revisa tu correo.");
        assertThat(campos.get(2).get("campo").asString()).isEqualTo("aceptaTerminos");
        assertThat(campos.get(2).get("mensaje").asString()).isEqualTo("Acepta los términos para continuar.");
        assertThat(campos.get(3).get("campo").asString()).isEqualTo("foto");
        assertThat(campos.get(3).get("mensaje").asString()).isEqualTo("La foto debe ser JPG o PNG.");
    }

    @Test
    void rechazaFotoDeMasDeCincoMegasYNoLaGuarda() throws Exception {
        String correo = nuevoCorreoEstudiante();
        int fotosAntes = contarFotos();
        byte[] pesada = new byte[5 * 1024 * 1024 + 1];

        mockMvc.perform(registro(
                        "ESTUDIANTE", "Ana Pérez", correo, "true",
                        "foto.png", "image/png", pesada))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.campos[0].campo").value("foto"))
                .andExpect(jsonPath("$.campos[0].mensaje").value("La foto pesa más de 5 MB."));

        assertThat(contarCuentas(correo)).isZero();
        assertThat(contarFotos()).isEqualTo(fotosAntes);
        assertThat(contarCorreos(correo)).isZero();
    }

    @Test
    void rechazaUnArchivoDeTextoAunqueSeDeclareComoJpg() throws Exception {
        String correo = nuevoCorreoEstudiante();
        int fotosAntes = contarFotos();
        byte[] texto = "esto no es una imagen".getBytes(StandardCharsets.UTF_8);

        mockMvc.perform(registro(
                        "ESTUDIANTE", "Ana Pérez", correo, "true",
                        "foto.jpg", "image/jpeg", texto))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.campos[0].campo").value("foto"))
                .andExpect(jsonPath("$.campos[0].mensaje").value("La foto debe ser JPG o PNG."));

        assertThat(contarCuentas(correo)).isZero();
        assertThat(contarFotos()).isEqualTo(fotosAntes);
        assertThat(contarCorreos(correo)).isZero();
    }

    @Test
    void rechazaNombreDemasiadoLargoYCorreoInstitucionalParecido() throws Exception {
        MvcResult resultado = mockMvc.perform(registro(
                        "ESTUDIANTE", "x".repeat(81), "ana@uce.edu.ec.com", "true",
                        "foto.png", "image/png", FOTO_PNG))
                .andExpect(status().isBadRequest())
                .andReturn();

        JsonNode campos = JSON.readTree(
                resultado.getResponse().getContentAsString(StandardCharsets.UTF_8)).get("campos");
        assertThat(campos).hasSize(2);
        assertThat(campos.get(0).get("mensaje").asString()).isEqualTo("El nombre admite hasta 80 letras.");
        assertThat(campos.get(1).get("mensaje").asString()).isEqualTo("Usa tu correo @uce.edu.ec");
    }

    @Test
    void rechazaElCaracterNuloEnNombreYCorreoSinCrearLaCuenta() throws Exception {
        String correo = nuevoCorreoEstudiante();
        int fotosAntes = contarFotos();
        int cuentasAntes = jdbc.queryForObject("SELECT count(*) FROM cuentas.cuenta", Integer.class);
        String nulo = "\0";

        mockMvc.perform(registro(
                        "ESTUDIANTE", "Ana" + nulo + "Pérez", correo, "true",
                        "foto.png", "image/png", FOTO_PNG))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.campos[0].campo").value("nombre"))
                .andExpect(jsonPath("$.campos[0].mensaje")
                        .value("El texto contiene un carácter no permitido."));
        assertThat(contarCuentas(correo)).isZero();
        assertThat(contarFotos()).isEqualTo(fotosAntes);
        assertThat(contarCorreos(correo)).isZero();

        String correoConNulo = "ana" + nulo + "@uce.edu.ec";
        mockMvc.perform(registro(
                        "ESTUDIANTE", "Ana Pérez", correoConNulo, "true",
                        "foto.png", "image/png", FOTO_PNG))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.campos[0].campo").value("correo"))
                .andExpect(jsonPath("$.campos[0].mensaje").value("Revisa tu correo."));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cuentas.cuenta", Integer.class))
                .isEqualTo(cuentasAntes);
        assertThat(contarFotos()).isEqualTo(fotosAntes);

        mockMvc.perform(post("/codigos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("correo", correoConNulo))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.campos[0].campo").value("correo"))
                .andExpect(jsonPath("$.campos[0].mensaje").value("Revisa tu correo."));

        mockMvc.perform(post("/sesiones")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(
                                Map.of("correo", correoConNulo, "codigo", "1234"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.campos[0].campo").value("correo"))
                .andExpect(jsonPath("$.campos[0].mensaje").value("Revisa tu correo."));
    }

    @Test
    void impideRegistrarDosVecesElMismoCorreoSinImportarMayusculas() throws Exception {
        String correo = nuevoCorreoEstudiante();
        long id = registrarEstudiante(correo);
        int fotosDespuesDelPrimero = contarFotos();
        assertThat(contarCorreos(correo)).isEqualTo(1);

        mockMvc.perform(registro(
                        "ESTUDIANTE", "Otra Persona", correo.toUpperCase(Locale.ROOT), "true",
                        "otra.png", "image/png", FOTO_PNG))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Cuenta existente"))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.detail").value("Ese correo ya está registrado."))
                .andExpect(jsonPath("$.codigo").value("CUENTA_EXISTENTE"));

        assertThat(contarCuentas(correo)).isEqualTo(1);
        assertThat(contarFotos()).isEqualTo(fotosDespuesDelPrimero);
        assertThat(contarCorreos(correo)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM cuentas.codigo_ingreso WHERE cuenta_id = ?", Integer.class, id)).isEqualTo(1);
    }

    @Test
    void pedirCodigoRespondeIgualSiLaCuentaNoExiste() throws Exception {
        String desconocido = nuevoCorreoEmpleador();

        mockMvc.perform(post("/codigos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pedirJson(desconocido)))
                .andExpect(status().isAccepted())
                .andExpect(content().string(""));

        assertThat(contarCuentas(desconocido)).isZero();
        assertThat(contarCorreos(desconocido)).isZero();
    }

    @Test
    void pedirCodigoValidaElCorreo() throws Exception {
        MvcResult sinCorreo = mockMvc.perform(post("/codigos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andReturn();
        assertThat(JSON.readTree(sinCorreo.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .get("campos").get(0).get("campo").asString()).isEqualTo("correo");
        assertThat(JSON.readTree(sinCorreo.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .get("campos").get(0).get("mensaje").asString()).isEqualTo("Escribe tu correo.");

        mockMvc.perform(post("/codigos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pedirJson("correo-malo")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.campos[0].campo").value("correo"))
                .andExpect(jsonPath("$.campos[0].mensaje").value("Revisa tu correo."));

        mockMvc.perform(post("/codigos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{no es json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.detail").value("No pudimos leer los datos enviados."));
    }

    @Test
    void pedirOtroCodigoAnulaElAnteriorYEnviaUnoNuevo() throws Exception {
        String correo = nuevoCorreoEstudiante();
        long id = registrarEstudiante(correo);
        String primero = leerUltimoCodigo(correo);

        String segundo = primero;
        for (int intento = 0; intento < 5 && segundo.equals(primero); intento++) {
            pedirCodigo(correo.toUpperCase(Locale.ROOT));
            segundo = leerUltimoCodigo(correo);
        }
        assertThat(segundo).isNotEqualTo(primero);
        assertThat(contarCorreos(correo)).isGreaterThanOrEqualTo(2);

        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM cuentas.codigo_ingreso WHERE cuenta_id = ?", Integer.class, id))
                .isGreaterThanOrEqualTo(2);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM cuentas.codigo_ingreso WHERE cuenta_id = ? AND usado_en IS NULL",
                Integer.class, id)).isEqualTo(1);
        assertThat(instante(
                "SELECT usado_en FROM cuentas.codigo_ingreso WHERE cuenta_id = ? ORDER BY id LIMIT 1", id))
                .isEqualTo(INICIO);

        mockMvc.perform(post("/sesiones")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"" + correo + "\",\"codigo\":\"" + primero + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("CODIGO_INVALIDO"));

        assertThat(iniciarSesion(correo, segundo).cuentaId()).isEqualTo(id);
    }
}
