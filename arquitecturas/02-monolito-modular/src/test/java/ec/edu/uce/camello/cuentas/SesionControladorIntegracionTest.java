package ec.edu.uce.camello.cuentas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.web.servlet.MvcResult;

import ec.edu.uce.camello.CamelloApplication;
import ec.edu.uce.pruebas.ConfiguracionDeCuentasDePrueba;
import tools.jackson.databind.JsonNode;

/** CAM-16: ingreso con código, sesiones, renovación de uso único, salida y roles. */
@ExtendWith(SpringExtension.class)
@SpringBootTest(
        classes = {CamelloApplication.class, ConfiguracionDeCuentasDePrueba.class},
        properties = {
                "camello.cuentas.directorio-fotos=target/fotos-de-prueba",
                "camello.correo.archivo=target/correo-de-prueba/bandeja.log"
        })
class SesionControladorIntegracionTest extends IntegracionDeCuentasBase {

    @Test
    void iniciaSesionConElCodigoDelCorreoCreaTokensYMarcaElCorreoVerificado() throws Exception {
        String correo = nuevoCorreoEstudiante();
        long cuentaId = registrarEstudiante(correo);
        String codigo = leerUltimoCodigo(correo);

        String respuesta = mockMvc.perform(post("/sesiones")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ingreso(correo.toUpperCase(Locale.ROOT), codigo)))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        SesionDePrueba sesion = leerSesion(JSON.readTree(respuesta));
        assertThat(sesion.token()).isNotBlank();
        assertThat(sesion.token().split("\\.")).hasSize(3);
        assertThat(sesion.tokenDeRenovacion()).isNotBlank();
        assertThat(sesion.tokenDeRenovacion().split("\\.")).hasSize(3);
        assertThat(sesion.tokenDeRenovacion()).isNotEqualTo(sesion.token());
        assertThat(sesion.venceEn()).isEqualTo(INICIO.plus(Duration.ofHours(1)));
        assertThat(sesion.cuentaId()).isEqualTo(cuentaId);
        assertThat(sesion.rol()).isEqualTo("ESTUDIANTE");
        assertThat(sesion.nombre()).isEqualTo("Ana Pérez");
        assertThat(sesion.correo()).isEqualTo(correo);
        assertThat(sesion.correoVerificado()).isTrue();
        assertThat(sesion.perfilCompleto()).isFalse();

        assertThat(jdbc.queryForObject(
                "SELECT correo_verificado FROM cuentas.cuenta WHERE id = ?", Boolean.class, cuentaId)).isTrue();
        assertThat(instante("""
                SELECT usado_en FROM cuentas.codigo_ingreso
                WHERE cuenta_id = ? ORDER BY id DESC LIMIT 1
                """, cuentaId)).isEqualTo(INICIO);

        Long sesionId = jdbc.queryForObject(
                "SELECT id FROM cuentas.sesion WHERE cuenta_id = ?", Long.class, cuentaId);
        assertThat(sesionId).isNotNull();
        String hashDeRenovacion = jdbc.queryForObject(
                "SELECT token_renovacion_hash FROM cuentas.sesion WHERE id = ?", String.class, sesionId);
        assertThat(hashDeRenovacion).matches("[0-9a-f]{64}").isNotEqualTo(sesion.tokenDeRenovacion());
        assertThat(instante("SELECT creada_en FROM cuentas.sesion WHERE id = ?", sesionId)).isEqualTo(INICIO);
        assertThat(instante("SELECT vence_en FROM cuentas.sesion WHERE id = ?", sesionId))
                .isEqualTo(INICIO.plus(Duration.ofDays(30)));
        assertThat(instante("SELECT cerrada_en FROM cuentas.sesion WHERE id = ?", sesionId)).isNull();

        mockMvc.perform(get("/prueba/autenticado")
                        .header(HttpHeaders.AUTHORIZATION, bearer(sesion.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cuentaId").value((int) cuentaId))
                .andExpect(jsonPath("$.sesionId").value((int) (long) sesionId))
                .andExpect(jsonPath("$.rol").value("ESTUDIANTE"));

        mockMvc.perform(get("/prueba/autenticado")
                        .header(HttpHeaders.AUTHORIZATION, bearer(sesion.tokenDeRenovacion())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("SIN_SESION"));
    }

    @Test
    void rechazaCodigoIncorrectoYCuentaElIntento() throws Exception {
        String correo = nuevoCorreoEstudiante();
        long cuentaId = registrarEstudiante(correo);
        String codigo = leerUltimoCodigo(correo);
        String incorrecto = codigo.equals("0000") ? "0001" : "0000";

        mockMvc.perform(post("/sesiones")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ingreso(correo, incorrecto)))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("about:blank"))
                .andExpect(jsonPath("$.title").value("Código inválido"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail").value("Pide un código nuevo e inténtalo otra vez."))
                .andExpect(jsonPath("$.codigo").value("CODIGO_INVALIDO"));

        assertThat(jdbc.queryForObject("""
                SELECT intentos_fallidos FROM cuentas.codigo_ingreso
                WHERE cuenta_id = ? ORDER BY id DESC LIMIT 1
                """, Integer.class, cuentaId)).isEqualTo(1);
        assertThat(instante("""
                SELECT usado_en FROM cuentas.codigo_ingreso
                WHERE cuenta_id = ? ORDER BY id DESC LIMIT 1
                """, cuentaId)).isNull();
        assertThat(jdbc.queryForObject(
                "SELECT correo_verificado FROM cuentas.cuenta WHERE id = ?", Boolean.class, cuentaId)).isFalse();
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM cuentas.sesion WHERE cuenta_id = ?", Integer.class, cuentaId)).isZero();

        SesionDePrueba sesion = iniciarSesion(correo, codigo);
        assertThat(sesion.cuentaId()).isEqualTo(cuentaId);
        assertThat(sesion.correoVerificado()).isTrue();
    }

    @Test
    void anulaElCodigoDespuesDeCincoIntentosFallidos() throws Exception {
        String correo = nuevoCorreoEstudiante();
        long cuentaId = registrarEstudiante(correo);
        String codigo = leerUltimoCodigo(correo);
        String incorrecto = codigo.equals("0000") ? "0001" : "0000";

        for (int intento = 1; intento <= 5; intento++) {
            mockMvc.perform(post("/sesiones")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(ingreso(correo, incorrecto)))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.codigo").value("CODIGO_INVALIDO"));
            assertThat(jdbc.queryForObject("""
                    SELECT intentos_fallidos FROM cuentas.codigo_ingreso
                    WHERE cuenta_id = ? ORDER BY id DESC LIMIT 1
                    """, Integer.class, cuentaId)).isEqualTo(intento);
        }

        mockMvc.perform(post("/sesiones")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ingreso(correo, codigo)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("CODIGO_INVALIDO"));

        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM cuentas.sesion WHERE cuenta_id = ?", Integer.class, cuentaId)).isZero();
        assertThat(instante("""
                SELECT usado_en FROM cuentas.codigo_ingreso
                WHERE cuenta_id = ? ORDER BY id DESC LIMIT 1
                """, cuentaId)).isNull();

        pedirCodigo(correo);
        SesionDePrueba sesion = iniciarSesion(correo, leerUltimoCodigo(correo));
        assertThat(sesion.cuentaId()).isEqualTo(cuentaId);
    }

    @Test
    void rechazaElCodigoVencidoYElNuevoSiSirve() throws Exception {
        String correo = nuevoCorreoEstudiante();
        long cuentaId = registrarEstudiante(correo);
        String vencido = leerUltimoCodigo(correo);

        reloj.avanzar(Duration.ofMinutes(10));
        mockMvc.perform(post("/sesiones")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ingreso(correo, vencido)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("CODIGO_INVALIDO"));

        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM cuentas.sesion WHERE cuenta_id = ?", Integer.class, cuentaId)).isZero();
        assertThat(jdbc.queryForObject("""
                SELECT intentos_fallidos FROM cuentas.codigo_ingreso
                WHERE cuenta_id = ? ORDER BY id DESC LIMIT 1
                """, Integer.class, cuentaId)).isZero();

        pedirCodigo(correo);
        String nuevo = leerUltimoCodigo(correo);
        SesionDePrueba sesion = iniciarSesion(correo, nuevo);
        assertThat(sesion.cuentaId()).isEqualTo(cuentaId);
        assertThat(sesion.venceEn()).isEqualTo(INICIO.plus(Duration.ofMinutes(10)).plus(Duration.ofHours(1)));
    }

    @Test
    void noPermiteReutilizarUnCodigoYaUsado() throws Exception {
        String correo = nuevoCorreoEstudiante();
        long cuentaId = registrarEstudiante(correo);
        String codigo = leerUltimoCodigo(correo);

        SesionDePrueba primera = iniciarSesion(correo, codigo);
        assertThat(primera.cuentaId()).isEqualTo(cuentaId);

        mockMvc.perform(post("/sesiones")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ingreso(correo, codigo)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("CODIGO_INVALIDO"));

        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM cuentas.sesion WHERE cuenta_id = ?", Integer.class, cuentaId)).isEqualTo(1);
        assertThat(instante("""
                SELECT usado_en FROM cuentas.codigo_ingreso
                WHERE cuenta_id = ? ORDER BY id DESC LIMIT 1
                """, cuentaId)).isEqualTo(INICIO);
    }

    @Test
    void rechazaIngresoConDatosInvalidosYNoRevelaSiLaCuentaExiste() throws Exception {
        String correo = nuevoCorreoEstudiante();
        long cuentaId = registrarEstudiante(correo);
        String codigo = leerUltimoCodigo(correo);

        MvcResult invalidos = mockMvc.perform(post("/sesiones")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"correo-malo\",\"codigo\":\"12\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.campos.length()").value(2))
                .andReturn();
        JsonNode campos = JSON.readTree(
                invalidos.getResponse().getContentAsString(StandardCharsets.UTF_8)).get("campos");
        assertThat(campos.get(0).get("campo").asString()).isEqualTo("correo");
        assertThat(campos.get(0).get("mensaje").asString()).isEqualTo("Revisa tu correo.");
        assertThat(campos.get(1).get("campo").asString()).isEqualTo("codigo");
        assertThat(campos.get(1).get("mensaje").asString()).isEqualTo("Escribe los 4 números del código.");

        MvcResult vacio = mockMvc.perform(post("/sesiones")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andReturn();
        JsonNode camposVacio = JSON.readTree(
                vacio.getResponse().getContentAsString(StandardCharsets.UTF_8)).get("campos");
        assertThat(camposVacio.get(0).get("campo").asString()).isEqualTo("correo");
        assertThat(camposVacio.get(0).get("mensaje").asString()).isEqualTo("Escribe tu correo.");
        assertThat(camposVacio.get(1).get("campo").asString()).isEqualTo("codigo");
        assertThat(camposVacio.get(1).get("mensaje").asString()).isEqualTo("Escribe los 4 números del código.");

        mockMvc.perform(post("/sesiones")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{no es json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.detail").value("No pudimos leer los datos enviados."));

        assertThat(jdbc.queryForObject("""
                SELECT intentos_fallidos FROM cuentas.codigo_ingreso
                WHERE cuenta_id = ? ORDER BY id DESC LIMIT 1
                """, Integer.class, cuentaId)).isZero();
        assertThat(instante("""
                SELECT usado_en FROM cuentas.codigo_ingreso
                WHERE cuenta_id = ? ORDER BY id DESC LIMIT 1
                """, cuentaId)).isNull();

        mockMvc.perform(post("/sesiones")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ingreso(nuevoCorreoEstudiante(), codigo)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("CODIGO_INVALIDO"))
                .andExpect(jsonPath("$.title").value("Código inválido"))
                .andExpect(jsonPath("$.detail").value("Pide un código nuevo e inténtalo otra vez."));
    }

    @Test
    void renuevaRotandoAmbosTokensYReiniciandoLaVigenciaDeRenovacion() throws Exception {
        String correo = nuevoCorreoEstudiante();
        long cuentaId = registrarEstudiante(correo);
        SesionDePrueba primera = iniciarSesion(correo, leerUltimoCodigo(correo));
        long sesionId = jdbc.queryForObject(
                "SELECT id FROM cuentas.sesion WHERE cuenta_id = ?", Long.class, cuentaId);

        reloj.avanzar(Duration.ofMinutes(30));
        SesionDePrueba segunda = renovar(primera.tokenDeRenovacion());

        assertThat(segunda.token()).isNotBlank().isNotEqualTo(primera.token());
        assertThat(segunda.tokenDeRenovacion()).isNotBlank().isNotEqualTo(primera.tokenDeRenovacion());
        assertThat(segunda.venceEn()).isEqualTo(
                INICIO.plus(Duration.ofMinutes(30)).plus(Duration.ofHours(1)));
        assertThat(segunda.cuentaId()).isEqualTo(cuentaId);
        assertThat(segunda.rol()).isEqualTo("ESTUDIANTE");
        assertThat(segunda.correoVerificado()).isTrue();
        assertThat(segunda.perfilCompleto()).isFalse();

        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM cuentas.sesion WHERE cuenta_id = ?", Integer.class, cuentaId)).isEqualTo(1);
        String hash = jdbc.queryForObject(
                "SELECT token_renovacion_hash FROM cuentas.sesion WHERE id = ?", String.class, sesionId);
        assertThat(hash).matches("[0-9a-f]{64}").isNotEqualTo(segunda.tokenDeRenovacion());
        assertThat(instante("SELECT creada_en FROM cuentas.sesion WHERE id = ?", sesionId)).isEqualTo(INICIO);
        assertThat(instante("SELECT vence_en FROM cuentas.sesion WHERE id = ?", sesionId))
                .isEqualTo(INICIO.plus(Duration.ofMinutes(30)).plus(Duration.ofDays(30)));
        assertThat(instante("SELECT cerrada_en FROM cuentas.sesion WHERE id = ?", sesionId)).isNull();

        mockMvc.perform(get("/prueba/autenticado")
                        .header(HttpHeaders.AUTHORIZATION, bearer(segunda.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sesionId").value((int) (long) sesionId));
        // El token de acceso anterior sigue sirviendo hasta su propia hora de vencimiento.
        mockMvc.perform(get("/prueba/autenticado")
                        .header(HttpHeaders.AUTHORIZATION, bearer(primera.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sesionId").value((int) (long) sesionId));

        SesionDePrueba tercera = renovar(segunda.tokenDeRenovacion());
        assertThat(tercera.tokenDeRenovacion()).isNotEqualTo(segunda.tokenDeRenovacion());
        assertThat(tercera.venceEn()).isEqualTo(
                INICIO.plus(Duration.ofMinutes(30)).plus(Duration.ofHours(1)));
    }

    @Test
    void reutilizarUnTokenDeRenovacionGastadoCierraLaSesion() throws Exception {
        String correo = nuevoCorreoEstudiante();
        long cuentaId = registrarEstudiante(correo);
        SesionDePrueba primera = iniciarSesion(correo, leerUltimoCodigo(correo));
        long sesionId = jdbc.queryForObject(
                "SELECT id FROM cuentas.sesion WHERE cuenta_id = ?", Long.class, cuentaId);

        reloj.avanzar(Duration.ofMinutes(5));
        SesionDePrueba segunda = renovar(primera.tokenDeRenovacion());

        mockMvc.perform(post("/sesiones/renovacion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(renovacion(primera.tokenDeRenovacion())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("Sin sesión"))
                .andExpect(jsonPath("$.detail").value("Inicia sesión para continuar."))
                .andExpect(jsonPath("$.codigo").value("SIN_SESION"));

        assertThat(instante("SELECT cerrada_en FROM cuentas.sesion WHERE id = ?", sesionId))
                .isEqualTo(INICIO.plus(Duration.ofMinutes(5)));

        mockMvc.perform(get("/prueba/autenticado")
                        .header(HttpHeaders.AUTHORIZATION, bearer(segunda.token())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("SIN_SESION"));
        mockMvc.perform(get("/prueba/autenticado")
                        .header(HttpHeaders.AUTHORIZATION, bearer(primera.token())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("SIN_SESION"));
        mockMvc.perform(post("/sesiones/renovacion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(renovacion(segunda.tokenDeRenovacion())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("SIN_SESION"));

        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM cuentas.sesion WHERE cuenta_id = ?", Integer.class, cuentaId)).isEqualTo(1);
    }

    @Test
    void rechazaLaRenovacionVencidaSinCerrarLaSesion() throws Exception {
        String correo = nuevoCorreoEstudiante();
        long cuentaId = registrarEstudiante(correo);
        SesionDePrueba sesion = iniciarSesion(correo, leerUltimoCodigo(correo));
        long sesionId = jdbc.queryForObject(
                "SELECT id FROM cuentas.sesion WHERE cuenta_id = ?", Long.class, cuentaId);

        reloj.avanzar(Duration.ofDays(30));
        mockMvc.perform(post("/sesiones/renovacion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(renovacion(sesion.tokenDeRenovacion())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("SIN_SESION"))
                .andExpect(jsonPath("$.detail").value("Inicia sesión para continuar."));

        assertThat(instante("SELECT cerrada_en FROM cuentas.sesion WHERE id = ?", sesionId)).isNull();
        assertThat(instante("SELECT vence_en FROM cuentas.sesion WHERE id = ?", sesionId))
                .isEqualTo(INICIO.plus(Duration.ofDays(30)));
    }

    @Test
    void rechazaRenovacionMalFormadaOConUnTokenDeAcceso() throws Exception {
        String correo = nuevoCorreoEstudiante();
        registrarEstudiante(correo);
        SesionDePrueba sesion = iniciarSesion(correo, leerUltimoCodigo(correo));
        reloj.avanzar(Duration.ofMinutes(1));

        mockMvc.perform(post("/sesiones/renovacion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(renovacion("no-es-un-token")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("SIN_SESION"));

        mockMvc.perform(post("/sesiones/renovacion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(renovacion(sesion.token())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("SIN_SESION"));

        mockMvc.perform(post("/sesiones/renovacion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.campos[0].campo").value("tokenDeRenovacion"))
                .andExpect(jsonPath("$.campos[0].mensaje").value("Envía el token de renovación."));

        mockMvc.perform(post("/sesiones/renovacion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tokenDeRenovacion\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[0].campo").value("tokenDeRenovacion"));

        mockMvc.perform(post("/sesiones/renovacion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{no es json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.detail").value("No pudimos leer los datos enviados."));

        // Los intentos rechazados no gastan ni cierran la sesión todavía válida.
        SesionDePrueba renovada = renovar(sesion.tokenDeRenovacion());
        assertThat(renovada.tokenDeRenovacion()).isNotEqualTo(sesion.tokenDeRenovacion());
    }

    @Test
    void cerrarSesionAnulaSoloLaRenovacionDeEsaSesionYElAccesoSigueHastaVencer() throws Exception {
        String correo = nuevoCorreoEstudiante();
        long cuentaId = registrarEstudiante(correo);
        SesionDePrueba sesionA = iniciarSesion(correo, leerUltimoCodigo(correo));

        pedirCodigo(correo);
        SesionDePrueba sesionB = iniciarSesion(correo, leerUltimoCodigo(correo));
        assertThat(sesionB.tokenDeRenovacion()).isNotEqualTo(sesionA.tokenDeRenovacion());
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM cuentas.sesion WHERE cuenta_id = ?", Integer.class, cuentaId)).isEqualTo(2);

        mockMvc.perform(delete("/sesiones/actual")
                        .header(HttpHeaders.AUTHORIZATION, bearer(sesionA.token())))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        long idDeSesionA = jdbc.queryForObject(
                "SELECT id FROM cuentas.sesion WHERE cuenta_id = ? ORDER BY id LIMIT 1", Long.class, cuentaId);
        long idDeSesionB = jdbc.queryForObject(
                "SELECT id FROM cuentas.sesion WHERE cuenta_id = ? ORDER BY id DESC LIMIT 1", Long.class, cuentaId);
        assertThat(idDeSesionA).isNotEqualTo(idDeSesionB);
        assertThat(jdbc.queryForObject(
                "SELECT token_renovacion_hash FROM cuentas.sesion WHERE id = ?", String.class, idDeSesionA))
                .startsWith("revocada:");
        assertThat(instante("SELECT cerrada_en FROM cuentas.sesion WHERE id = ?", idDeSesionA)).isNull();
        assertThat(instante("SELECT cerrada_en FROM cuentas.sesion WHERE id = ?", idDeSesionB)).isNull();

        mockMvc.perform(post("/sesiones/renovacion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(renovacion(sesionA.tokenDeRenovacion())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("SIN_SESION"));

        // El token de acceso de la sesión cerrada sigue sirviendo hasta su hora de vencimiento.
        mockMvc.perform(get("/prueba/autenticado")
                        .header(HttpHeaders.AUTHORIZATION, bearer(sesionA.token())))
                .andExpect(status().isOk());
        mockMvc.perform(get("/prueba/autenticado")
                        .header(HttpHeaders.AUTHORIZATION, bearer(sesionB.token())))
                .andExpect(status().isOk());

        SesionDePrueba renovadaB = renovar(sesionB.tokenDeRenovacion());
        assertThat(renovadaB.tokenDeRenovacion()).isNotEqualTo(sesionB.tokenDeRenovacion());

        reloj.avanzar(Duration.ofHours(1));
        mockMvc.perform(get("/prueba/autenticado")
                        .header(HttpHeaders.AUTHORIZATION, bearer(sesionA.token())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("SIN_SESION"));
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM cuentas.sesion WHERE cuenta_id = ?", Integer.class, cuentaId)).isEqualTo(2);
    }

    @Test
    void elTokenDeAccesoVenceAunqueLaSesionSigaActivaYPuedaRenovarse() throws Exception {
        String correo = nuevoCorreoEstudiante();
        long cuentaId = registrarEstudiante(correo);
        SesionDePrueba sesion = iniciarSesion(correo, leerUltimoCodigo(correo));
        long sesionId = jdbc.queryForObject(
                "SELECT id FROM cuentas.sesion WHERE cuenta_id = ?", Long.class, cuentaId);

        reloj.avanzar(Duration.ofHours(1));
        mockMvc.perform(get("/prueba/autenticado")
                        .header(HttpHeaders.AUTHORIZATION, bearer(sesion.token())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("SIN_SESION"));

        SesionDePrueba renovada = renovar(sesion.tokenDeRenovacion());
        assertThat(renovada.venceEn()).isEqualTo(INICIO.plus(Duration.ofHours(2)));
        mockMvc.perform(get("/prueba/autenticado")
                        .header(HttpHeaders.AUTHORIZATION, bearer(renovada.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sesionId").value((int) sesionId));
        assertThat(instante("SELECT cerrada_en FROM cuentas.sesion WHERE id = ?", sesionId)).isNull();
    }

    @Test
    void unaCuentaNoPuedeUsarLasFuncionesDelOtroRol() throws Exception {
        String correoEstudiante = nuevoCorreoEstudiante();
        long idEstudiante = registrarEstudiante(correoEstudiante);
        SesionDePrueba estudiante = iniciarSesion(correoEstudiante, leerUltimoCodigo(correoEstudiante));

        String correoEmpleador = nuevoCorreoEmpleador();
        long idEmpleador = registrarEmpleador(correoEmpleador);
        SesionDePrueba empleador = iniciarSesion(correoEmpleador, leerUltimoCodigo(correoEmpleador));

        mockMvc.perform(get("/prueba/estudiante")
                        .header(HttpHeaders.AUTHORIZATION, bearer(estudiante.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.funcion").value("estudiante"))
                .andExpect(jsonPath("$.cuentaId").value((int) idEstudiante));

        mockMvc.perform(get("/prueba/empleador")
                        .header(HttpHeaders.AUTHORIZATION, bearer(estudiante.token())))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Sin permiso"))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.detail").value("Esta acción no te corresponde."))
                .andExpect(jsonPath("$.codigo").value("SIN_PERMISO"));

        mockMvc.perform(get("/prueba/empleador")
                        .header(HttpHeaders.AUTHORIZATION, bearer(empleador.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.funcion").value("empleador"))
                .andExpect(jsonPath("$.cuentaId").value((int) idEmpleador));

        mockMvc.perform(get("/prueba/estudiante")
                        .header(HttpHeaders.AUTHORIZATION, bearer(empleador.token())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("SIN_PERMISO"))
                .andExpect(jsonPath("$.detail").value("Esta acción no te corresponde."));

        mockMvc.perform(get("/prueba/estudiante"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("SIN_SESION"));

        mockMvc.perform(get("/prueba/publico"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publico").value(true));
        mockMvc.perform(get("/salud"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ARRIBA"));
        mockMvc.perform(get("/catalogos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.carreras.length()").value(8));
    }

    @Test
    void exigeUnBearerValidoEnLasOperacionesPrivadas() throws Exception {
        String[] cabecerasInvalidas = {null, "", "Bearer", "Bearer ", "Basic abc", "Bearer basura", "Bearer a.b.c"};
        for (String cabecera : cabecerasInvalidas) {
            var peticion = get("/prueba/autenticado");
            if (cabecera != null) {
                peticion.header(HttpHeaders.AUTHORIZATION, cabecera);
            }
            mockMvc.perform(peticion)
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.title").value("Sin sesión"))
                    .andExpect(jsonPath("$.detail").value("Inicia sesión para continuar."))
                    .andExpect(jsonPath("$.codigo").value("SIN_SESION"));

            var salir = delete("/sesiones/actual");
            if (cabecera != null) {
                salir.header(HttpHeaders.AUTHORIZATION, cabecera);
            }
            mockMvc.perform(salir)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.codigo").value("SIN_SESION"));
        }
    }

    @Test
    void perfilCompletoDependeDelRolYDeSusDatosDePerfil() throws Exception {
        String correoEstudiante = nuevoCorreoEstudiante();
        long idEstudiante = registrarEstudiante(correoEstudiante);
        SesionDePrueba estudiante = iniciarSesion(correoEstudiante, leerUltimoCodigo(correoEstudiante));
        assertThat(estudiante.perfilCompleto()).isFalse();

        String correoEmpleador = nuevoCorreoEmpleador();
        long idEmpleador = registrarEmpleador(correoEmpleador);
        SesionDePrueba empleador = iniciarSesion(correoEmpleador, leerUltimoCodigo(correoEmpleador));
        assertThat(empleador.perfilCompleto()).isFalse();

        jdbc.update("""
                UPDATE cuentas.estudiante
                SET carrera = (SELECT nombre FROM carrera ORDER BY orden LIMIT 1),
                    semestre = 1,
                    fecha_nacimiento = DATE '2003-05-10'
                WHERE cuenta_id = ?
                """, idEstudiante);
        jdbc.update("""
                UPDATE cuentas.negocio
                SET nombre = ?,
                    tipo = (SELECT nombre FROM tipo_negocio ORDER BY orden LIMIT 1),
                    barrio = (SELECT nombre FROM barrio ORDER BY orden LIMIT 1),
                    direccion = ?
                WHERE cuenta_id = ?
                """, "Cafetería Central", "Av. Universidad 123", idEmpleador);

        SesionDePrueba estudianteRenovado = renovar(estudiante.tokenDeRenovacion());
        assertThat(estudianteRenovado.perfilCompleto()).isTrue();
        assertThat(estudianteRenovado.cuentaId()).isEqualTo(idEstudiante);
        assertThat(estudianteRenovado.correoVerificado()).isTrue();

        SesionDePrueba empleadorRenovado = renovar(empleador.tokenDeRenovacion());
        assertThat(empleadorRenovado.perfilCompleto()).isTrue();
        assertThat(empleadorRenovado.cuentaId()).isEqualTo(idEmpleador);
        assertThat(empleadorRenovado.correoVerificado()).isTrue();
    }

    @Test
    void permiteCorsDesdeLaWebLocal() throws Exception {
        mockMvc.perform(options("/sesiones/actual")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "DELETE")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"))
                .andExpect(header().string(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, containsString("DELETE")));

        mockMvc.perform(options("/cuentas")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"))
                .andExpect(header().string(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, containsString("POST")));

        mockMvc.perform(options("/sesiones")
                        .header(HttpHeaders.ORIGIN, "http://malicioso.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isForbidden());
    }

    private static String ingreso(String correo, String codigo) {
        return "{\"correo\":\"" + correo + "\",\"codigo\":\"" + codigo + "\"}";
    }

    private static String renovacion(String tokenDeRenovacion) {
        return "{\"tokenDeRenovacion\":\"" + tokenDeRenovacion + "\"}";
    }
}
