package ec.edu.uce.camello.cuentas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import ec.edu.uce.camello.cuentas.dominio.Rol;
import ec.edu.uce.pruebas.PruebaConDatos;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** CAM-24: perfil del negocio, revisión simulada, privacidad, nota y estudiantes que trabajaron. */
class NegocioControladorIntegracionTest extends PruebaConDatos {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private CuentaRepositorio cuentas;

    @Test
    void devuelveLaCuentaConNegocioYDireccionNull() throws Exception {
        long negocio = crearCuenta(Rol.EMPLEADOR, "Raúl Mena");
        String sesion = sesionDe(negocio, Rol.EMPLEADOR);

        verMiNegocio(sesion)
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value((int) negocio))
                .andExpect(jsonPath("$.rol").value("EMPLEADOR"))
                .andExpect(jsonPath("$.nombre").value("Raúl Mena"))
                .andExpect(jsonPath("$.correo", endsWith("@uce.edu.ec")))
                .andExpect(jsonPath("$.correoVerificado").value(true))
                .andExpect(jsonPath("$.negocio").isEmpty())
                .andExpect(jsonPath("$.direccion").isEmpty());

        assertThat(cuentas.perfilCompleto(negocio, Rol.EMPLEADOR)).isFalse();
    }

    @Test
    void exigeSesionYQueLaCuentaSeaDeEmpleador() throws Exception {
        long estudiante = crearCuenta(Rol.ESTUDIANTE, "Ana Pérez");
        long empleador = crearCuenta(Rol.EMPLEADOR, "Raúl Mena");
        String sesionEstudiante = sesionDe(estudiante, Rol.ESTUDIANTE);
        String sesionEmpleador = sesionDe(empleador, Rol.EMPLEADOR);

        mockMvc.perform(get("/negocios/yo"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("SIN_SESION"));
        mockMvc.perform(put("/negocios/yo")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("SIN_SESION"));

        verMiNegocio(sesionEstudiante)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("SIN_PERMISO"));
        guardar(sesionEstudiante, negocioValido())
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("SIN_PERMISO"));

        // Aunque el token dijera EMPLEADOR, la cuenta real del estudiante no puede tocar un negocio.
        String sesionForjada = sesionDe(estudiante, Rol.EMPLEADOR);
        verMiNegocio(sesionForjada)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("SIN_PERMISO"));
        guardar(sesionForjada, negocioValido())
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("SIN_PERMISO"));

        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM cuentas.negocio WHERE cuenta_id = ? AND nombre IS NOT NULL",
                Integer.class, estudiante)).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM cuentas.negocio WHERE cuenta_id = ? AND nombre IS NOT NULL",
                Integer.class, empleador)).isZero();
        verMiNegocio(sesionEmpleador).andExpect(status().isOk());
    }

    @Test
    void cadaNegocioSoloEditaElSuyo() throws Exception {
        long negocioA = crearCuenta(Rol.EMPLEADOR, "Raúl Mena");
        long negocioB = crearCuenta(Rol.EMPLEADOR, "Lucía Herrera");
        String sesionA = sesionDe(negocioA, Rol.EMPLEADOR);
        String sesionB = sesionDe(negocioB, Rol.EMPLEADOR);

        guardar(sesionA, negocioValido()).andExpect(status().isOk());
        Map<String, Object> deB = negocioValido();
        deB.put("nombreNegocio", "Cafetería La Gasca");
        deB.put("tipo", "Cafetería");
        deB.put("barrio", "La Gasca");
        deB.put("direccion", "Av. América N21-45");
        guardar(sesionB, deB).andExpect(status().isOk());

        assertThat(jdbcTemplate.queryForObject(
                "SELECT nombre FROM cuentas.negocio WHERE cuenta_id = ?", String.class, negocioA))
                .isEqualTo("Librería El Portal");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT direccion FROM cuentas.negocio WHERE cuenta_id = ?", String.class, negocioA))
                .isEqualTo("Calle de ejemplo N24-10");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT nombre FROM cuentas.negocio WHERE cuenta_id = ?", String.class, negocioB))
                .isEqualTo("Cafetería La Gasca");

        String sesionEstudiante = sesionDe(crearCuenta(Rol.ESTUDIANTE, "Ana Pérez"), Rol.ESTUDIANTE);
        verNegocio(sesionEstudiante, negocioA)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombreNegocio").value("Librería El Portal"));
        verNegocio(sesionEstudiante, negocioB)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombreNegocio").value("Cafetería La Gasca"));
    }

    @Test
    void guardaElPerfilYLoDevuelveConLaDireccionSoloAlDueno() throws Exception {
        long negocio = crearCuenta(Rol.EMPLEADOR, "Raúl Mena");
        String sesion = sesionDe(negocio, Rol.EMPLEADOR);
        jdbcTemplate.update(
                "UPDATE cuentas.cuenta SET creada_en = TIMESTAMPTZ '2026-10-06 04:30:00+00' WHERE id = ?",
                negocio);
        String correo = cuentas.buscarPorId(negocio).orElseThrow().correo();
        assertThat(cuentas.perfilCompleto(negocio, Rol.EMPLEADOR)).isFalse();

        guardar(sesion, negocioValido())
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value((int) negocio))
                .andExpect(jsonPath("$.rol").value("EMPLEADOR"))
                .andExpect(jsonPath("$.nombre").value("Raúl Mena"))
                .andExpect(jsonPath("$.correo").value(correo))
                .andExpect(jsonPath("$.correoVerificado").value(true))
                .andExpect(jsonPath("$.direccion").value("Calle de ejemplo N24-10"))
                .andExpect(jsonPath("$.negocio.id").value((int) negocio))
                .andExpect(jsonPath("$.negocio.nombreNegocio").value("Librería El Portal"))
                .andExpect(jsonPath("$.negocio.tipo").value("Librería"))
                .andExpect(jsonPath("$.negocio.barrio").value("La Floresta"))
                .andExpect(jsonPath("$.negocio.buscaAyudaEn",
                        containsInAnyOrder("Computadoras", "Inventario")))
                .andExpect(jsonPath("$.negocio.estilos", containsInAnyOrder(
                        "EXPLICA_AL_INICIO", "TRANQUILO", "ENSENA_DESDE_CERO",
                        "HORARIO_CONVERSABLE", "EN_EQUIPO")))
                .andExpect(jsonPath("$.negocio.promesas",
                        containsInAnyOrder("FALTAR_EN_EXAMENES", "DA_ALMUERZO")))
                .andExpect(jsonPath("$.negocio.responsable").value("Raúl Mena"))
                .andExpect(jsonPath("$.negocio.fotoUrl").value("/fotos/prueba.png"))
                .andExpect(jsonPath("$.negocio.desde").value("2026-10-05"))
                .andExpect(jsonPath("$.negocio.estudiantesQueTrabajaron").value(0))
                .andExpect(jsonPath("$.negocio.seguridad.correoVerificado").value(true))
                .andExpect(jsonPath("$.negocio.seguridad.identidad").value("EN_REVISION"))
                .andExpect(jsonPath("$.negocio.seguridad.direccion").value("NO_PEDIDA"))
                .andExpect(jsonPath("$.negocio.nota.promedio").isEmpty())
                .andExpect(jsonPath("$.negocio.nota.cantidad").value(0))
                .andExpect(jsonPath("$.negocio.direccion").doesNotExist())
                .andExpect(jsonPath("$.negocio.correo").doesNotExist())
                .andExpect(jsonPath("$.negocio.pideRevisionDe").doesNotExist());

        assertThat(cuentas.perfilCompleto(negocio, Rol.EMPLEADOR)).isTrue();
        Map<String, Object> fila = jdbcTemplate.queryForMap("""
                SELECT nombre, tipo, barrio, direccion, revision_identidad, revision_direccion
                FROM cuentas.negocio WHERE cuenta_id = ?
                """, negocio);
        assertThat(fila.get("nombre")).isEqualTo("Librería El Portal");
        assertThat(fila.get("tipo")).isEqualTo("Librería");
        assertThat(fila.get("barrio")).isEqualTo("La Floresta");
        assertThat(fila.get("direccion")).isEqualTo("Calle de ejemplo N24-10");
        assertThat(fila.get("revision_identidad")).isEqualTo("EN_REVISION");
        assertThat(fila.get("revision_direccion")).isEqualTo("NO_PEDIDA");
        assertThat(rasgosDe(negocio, "BUSCA_AYUDA"))
                .containsExactly("Computadoras", "Inventario");
        assertThat(rasgosDe(negocio, "ESTILO")).containsExactlyInAnyOrder(
                "EXPLICA_AL_INICIO", "TRANQUILO", "ENSENA_DESDE_CERO",
                "HORARIO_CONVERSABLE", "EN_EQUIPO");
        assertThat(rasgosDe(negocio, "PROMESA"))
                .containsExactlyInAnyOrder("FALTAR_EN_EXAMENES", "DA_ALMUERZO");

        verMiNegocio(sesion)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.direccion").value("Calle de ejemplo N24-10"))
                .andExpect(jsonPath("$.negocio.nombreNegocio").value("Librería El Portal"));

        long estudiante = crearCuenta(Rol.ESTUDIANTE, "Ana Pérez");
        String sesionEstudiante = sesionDe(estudiante, Rol.ESTUDIANTE);
        verNegocio(sesionEstudiante, negocio)
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value((int) negocio))
                .andExpect(jsonPath("$.nombreNegocio").value("Librería El Portal"))
                .andExpect(jsonPath("$.tipo").value("Librería"))
                .andExpect(jsonPath("$.barrio").value("La Floresta"))
                .andExpect(jsonPath("$.buscaAyudaEn",
                        containsInAnyOrder("Computadoras", "Inventario")))
                .andExpect(jsonPath("$.estilos", containsInAnyOrder(
                        "EXPLICA_AL_INICIO", "TRANQUILO", "ENSENA_DESDE_CERO",
                        "HORARIO_CONVERSABLE", "EN_EQUIPO")))
                .andExpect(jsonPath("$.promesas",
                        containsInAnyOrder("FALTAR_EN_EXAMENES", "DA_ALMUERZO")))
                .andExpect(jsonPath("$.responsable").value("Raúl Mena"))
                .andExpect(jsonPath("$.fotoUrl").value("/fotos/prueba.png"))
                .andExpect(jsonPath("$.desde").value("2026-10-05"))
                .andExpect(jsonPath("$.estudiantesQueTrabajaron").value(0))
                .andExpect(jsonPath("$.seguridad.correoVerificado").value(true))
                .andExpect(jsonPath("$.seguridad.identidad").value("EN_REVISION"))
                .andExpect(jsonPath("$.seguridad.direccion").value("NO_PEDIDA"))
                .andExpect(jsonPath("$.nota.promedio").isEmpty())
                .andExpect(jsonPath("$.nota.cantidad").value(0))
                .andExpect(jsonPath("$.direccion").doesNotExist())
                .andExpect(jsonPath("$.correo").doesNotExist())
                .andExpect(jsonPath("$.pideRevisionDe").doesNotExist())
                .andExpect(content().string(not(containsString("Calle de ejemplo N24-10"))))
                .andExpect(content().string(not(containsString(correo))));

        mockMvc.perform(get("/negocios/" + negocio))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("SIN_SESION"));
    }

    @Test
    void reemplazaLosRasgosYConservaLaRevisionAlcanzada() throws Exception {
        long negocio = crearCuenta(Rol.EMPLEADOR, "Raúl Mena");
        String sesion = sesionDe(negocio, Rol.EMPLEADOR);

        guardar(sesion, negocioValido())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.negocio.seguridad.identidad").value("EN_REVISION"))
                .andExpect(jsonPath("$.negocio.seguridad.direccion").value("NO_PEDIDA"));

        Map<String, Object> segundo = negocio(
                "Cafetería La Gasca",
                "Cafetería",
                "La Gasca",
                List.of("Atención al público"),
                List.of("DEJA_DESCUBRIR", "CON_MOVIMIENTO", "BUSCA_EXPERIENCIA",
                        "HORARIO_FIJO", "A_TU_RITMO"),
                List.of(),
                "Av. América N21-45",
                List.of("DIRECCION"));

        guardar(sesion, segundo)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.negocio.nombreNegocio").value("Cafetería La Gasca"))
                .andExpect(jsonPath("$.negocio.tipo").value("Cafetería"))
                .andExpect(jsonPath("$.negocio.barrio").value("La Gasca"))
                .andExpect(jsonPath("$.negocio.buscaAyudaEn", contains("Atención al público")))
                .andExpect(jsonPath("$.negocio.estilos", containsInAnyOrder(
                        "DEJA_DESCUBRIR", "CON_MOVIMIENTO", "BUSCA_EXPERIENCIA",
                        "HORARIO_FIJO", "A_TU_RITMO")))
                .andExpect(jsonPath("$.negocio.promesas.length()").value(0))
                .andExpect(jsonPath("$.direccion").value("Av. América N21-45"))
                .andExpect(jsonPath("$.negocio.seguridad.identidad").value("EN_REVISION"))
                .andExpect(jsonPath("$.negocio.seguridad.direccion").value("EN_REVISION"));

        assertThat(rasgosDe(negocio, "BUSCA_AYUDA")).containsExactly("Atención al público");
        assertThat(rasgosDe(negocio, "ESTILO")).containsExactlyInAnyOrder(
                "DEJA_DESCUBRIR", "CON_MOVIMIENTO", "BUSCA_EXPERIENCIA",
                "HORARIO_FIJO", "A_TU_RITMO");
        assertThat(rasgosDe(negocio, "PROMESA")).isEmpty();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM cuentas.negocio_rasgo WHERE negocio_id = ?", Integer.class, negocio))
                .isEqualTo(6);
    }

    @Test
    void laRevisionSimuladaSoloAvanzaYNoSePierde() throws Exception {
        long negocio = crearCuenta(Rol.EMPLEADOR, "Raúl Mena");
        String sesion = sesionDe(negocio, Rol.EMPLEADOR);

        Map<String, Object> sinPedir = negocioValido();
        sinPedir.remove("pideRevisionDe");
        guardar(sesion, sinPedir)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.negocio.seguridad.identidad").value("NO_PEDIDA"))
                .andExpect(jsonPath("$.negocio.seguridad.direccion").value("NO_PEDIDA"));

        guardar(sesion, negocioValido())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.negocio.seguridad.identidad").value("EN_REVISION"))
                .andExpect(jsonPath("$.negocio.seguridad.direccion").value("NO_PEDIDA"));

        Map<String, Object> otroNombre = negocioValido();
        otroNombre.remove("pideRevisionDe");
        otroNombre.put("nombreNegocio", "Librería El Portal 2");
        guardar(sesion, otroNombre)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.negocio.nombreNegocio").value("Librería El Portal 2"))
                .andExpect(jsonPath("$.negocio.seguridad.identidad").value("EN_REVISION"))
                .andExpect(jsonPath("$.negocio.seguridad.direccion").value("NO_PEDIDA"));

        jdbcTemplate.update(
                "UPDATE cuentas.negocio SET revision_identidad = 'REVISADA' WHERE cuenta_id = ?", negocio);

        Map<String, Object> pideAmbas = negocioValido();
        pideAmbas.put("pideRevisionDe", List.of("IDENTIDAD", "DIRECCION"));
        guardar(sesion, pideAmbas)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.negocio.seguridad.identidad").value("REVISADA"))
                .andExpect(jsonPath("$.negocio.seguridad.direccion").value("EN_REVISION"));

        guardar(sesion, otroNombre)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.negocio.seguridad.identidad").value("REVISADA"))
                .andExpect(jsonPath("$.negocio.seguridad.direccion").value("EN_REVISION"));

        assertThat(jdbcTemplate.queryForObject(
                "SELECT revision_identidad FROM cuentas.negocio WHERE cuenta_id = ?", String.class, negocio))
                .isEqualTo("REVISADA");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT revision_direccion FROM cuentas.negocio WHERE cuenta_id = ?", String.class, negocio))
                .isEqualTo("EN_REVISION");
    }

    @Test
    void rechazaCuerpoVacioConLosCamposObligatorios() throws Exception {
        long negocio = crearCuenta(Rol.EMPLEADOR, "Raúl Mena");
        String sesion = sesionDe(negocio, Rol.EMPLEADOR);

        String respuesta = mockMvc.perform(put("/negocios/yo")
                        .header(HttpHeaders.AUTHORIZATION, sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        JsonNode campos = JSON.readTree(respuesta).get("campos");
        List<String> nombres = new ArrayList<>();
        campos.forEach(campo -> nombres.add(campo.get("campo").asString()));
        assertThat(nombres).containsExactlyInAnyOrder(
                "nombreNegocio", "tipo", "barrio", "direccion",
                "buscaAyudaEn", "estilos", "promesas");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM cuentas.negocio WHERE cuenta_id = ? AND nombre IS NOT NULL",
                Integer.class, negocio)).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM cuentas.negocio_rasgo WHERE negocio_id = ?", Integer.class, negocio))
                .isZero();

        mockMvc.perform(put("/negocios/yo")
                        .header(HttpHeaders.AUTHORIZATION, sesion)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"));
    }

    @Test
    void noGuardaUnPerfilInvalidoYConservaElAnterior() throws Exception {
        long negocio = crearCuenta(Rol.EMPLEADOR, "Raúl Mena");
        String sesion = sesionDe(negocio, Rol.EMPLEADOR);

        Map<String, Object> invalido = negocioValido();
        invalido.put("nombreNegocio", "X");
        invalido.put("buscaAyudaEn", List.of("Excel", " excel "));
        invalido.put("estilos", List.of(
                "TRANQUILO", "TRANQUILO", "EN_EQUIPO", "A_TU_RITMO", "HORARIO_FIJO"));
        invalido.put("promesas", List.of("REGALAR_AUTO"));
        invalido.put("direccion", "Casa");
        invalido.put("pideRevisionDe", List.of("DOCUMENTO"));

        String respuesta = guardar(sesion, invalido)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        JsonNode campos = JSON.readTree(respuesta).get("campos");
        List<String> nombres = new ArrayList<>();
        campos.forEach(campo -> nombres.add(campo.get("campo").asString()));
        assertThat(nombres).containsExactlyInAnyOrder(
                "nombreNegocio", "buscaAyudaEn", "estilos", "promesas",
                "direccion", "pideRevisionDe");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM cuentas.negocio WHERE cuenta_id = ? AND nombre IS NOT NULL",
                Integer.class, negocio)).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM cuentas.negocio_rasgo WHERE negocio_id = ?", Integer.class, negocio))
                .isZero();

        guardar(sesion, negocioValido()).andExpect(status().isOk());

        Map<String, Object> segundoInvalido = negocioValido();
        segundoInvalido.put("nombreNegocio", " ".repeat(2) + "a".repeat(81));
        segundoInvalido.put("buscaAyudaEn", List.of("x".repeat(25)));
        segundoInvalido.put("estilos", List.of(
                "TRANQUILO", "TRANQUILO", "EN_EQUIPO", "A_TU_RITMO", "HORARIO_FIJO"));
        segundoInvalido.put("promesas", List.of("DA_ALMUERZO", "DA_ALMUERZO"));
        segundoInvalido.put("direccion", "x".repeat(161));
        segundoInvalido.put("pideRevisionDe", List.of("IDENTIDAD", "IDENTIDAD"));

        guardar(sesion, segundoInvalido)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"));

        verMiNegocio(sesion)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.negocio.nombreNegocio").value("Librería El Portal"))
                .andExpect(jsonPath("$.negocio.tipo").value("Librería"))
                .andExpect(jsonPath("$.negocio.barrio").value("La Floresta"))
                .andExpect(jsonPath("$.negocio.buscaAyudaEn",
                        containsInAnyOrder("Computadoras", "Inventario")))
                .andExpect(jsonPath("$.negocio.promesas",
                        containsInAnyOrder("FALTAR_EN_EXAMENES", "DA_ALMUERZO")))
                .andExpect(jsonPath("$.direccion").value("Calle de ejemplo N24-10"))
                .andExpect(jsonPath("$.negocio.seguridad.identidad").value("EN_REVISION"))
                .andExpect(jsonPath("$.negocio.seguridad.direccion").value("NO_PEDIDA"));

        assertThat(rasgosDe(negocio, "ESTILO")).containsExactlyInAnyOrder(
                "EXPLICA_AL_INICIO", "TRANQUILO", "ENSENA_DESDE_CERO",
                "HORARIO_CONVERSABLE", "EN_EQUIPO");
        assertThat(rasgosDe(negocio, "PROMESA"))
                .containsExactlyInAnyOrder("FALTAR_EN_EXAMENES", "DA_ALMUERZO");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM cuentas.negocio_rasgo WHERE negocio_id = ?", Integer.class, negocio))
                .isEqualTo(9);
    }

    @Test
    void rechazaElCaracterNuloEnNombreDireccionYBuscaAyudaEnYNoGuardaNada() throws Exception {
        long negocio = crearCuenta(Rol.EMPLEADOR, "Raúl Mena");
        String sesion = sesionDe(negocio, Rol.EMPLEADOR);
        String nulo = "\0";

        Map<String, Object> conNombreNulo = negocioValido();
        conNombreNulo.put("nombreNegocio", "Librería" + nulo + " El Portal");
        guardar(sesion, conNombreNulo)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.campos[0].campo").value("nombreNegocio"))
                .andExpect(jsonPath("$.campos[0].mensaje")
                        .value("El texto contiene un carácter no permitido."));

        Map<String, Object> conDireccionNula = negocioValido();
        conDireccionNula.put("direccion", "Calle" + nulo + " de ejemplo N24-10");
        guardar(sesion, conDireccionNula)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.campos[0].campo").value("direccion"))
                .andExpect(jsonPath("$.campos[0].mensaje")
                        .value("El texto contiene un carácter no permitido."));

        Map<String, Object> conAyudaNula = negocioValido();
        conAyudaNula.put("buscaAyudaEn", List.of("Computa" + nulo + "doras"));
        guardar(sesion, conAyudaNula)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.campos[0].campo").value("buscaAyudaEn"))
                .andExpect(jsonPath("$.campos[0].mensaje")
                        .value("El texto contiene un carácter no permitido."));

        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM cuentas.negocio WHERE cuenta_id = ? AND nombre IS NOT NULL",
                Integer.class, negocio)).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM cuentas.negocio_rasgo WHERE negocio_id = ?", Integer.class, negocio))
                .isZero();

        guardar(sesion, negocioValido()).andExpect(status().isOk());

        Map<String, Object> segundoConNombreNulo = negocioValido();
        segundoConNombreNulo.put("nombreNegocio", "Otro" + nulo + " Negocio");
        segundoConNombreNulo.put("buscaAyudaEn", List.of("Excel", "Lectura"));
        guardar(sesion, segundoConNombreNulo)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.campos[0].campo").value("nombreNegocio"));

        verMiNegocio(sesion)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.negocio.nombreNegocio").value("Librería El Portal"))
                .andExpect(jsonPath("$.negocio.buscaAyudaEn",
                        containsInAnyOrder("Computadoras", "Inventario")))
                .andExpect(jsonPath("$.direccion").value("Calle de ejemplo N24-10"));
    }

    @Test
    void elPerfilPublicoNoExisteSiNoHayPerfilONoExisteLaCuenta() throws Exception {
        long estudiante = crearCuenta(Rol.ESTUDIANTE, "Ana Pérez");
        long empleadorSinPerfil = crearCuenta(Rol.EMPLEADOR, "Raúl Mena");
        String sesion = sesionDe(estudiante, Rol.ESTUDIANTE);

        verNegocio(sesion, empleadorSinPerfil)
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.codigo").value("NO_EXISTE"));
        verNegocio(sesion, estudiante)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NO_EXISTE"));
        verNegocio(sesion, 999_999L)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NO_EXISTE"));

        mockMvc.perform(get("/negocios/999999"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("SIN_SESION"));
    }

    @Test
    void muestraLaNotaVisibleDelNegocioYLosEstudiantesQueTrabajaron() throws Exception {
        long negocio = crearCuenta(Rol.EMPLEADOR, "Raúl Mena");
        String sesionNegocio = sesionDe(negocio, Rol.EMPLEADOR);
        guardar(sesionNegocio, negocioValido()).andExpect(status().isOk());

        long estudianteA = crearCuenta(Rol.ESTUDIANTE, "Ana Pérez");
        long estudianteB = crearCuenta(Rol.ESTUDIANTE, "Beto Ruiz");
        long estudianteC = crearCuenta(Rol.ESTUDIANTE, "Carla Mora");
        String sesionEstudiante = sesionDe(estudianteA, Rol.ESTUDIANTE);

        long oferta1 = crearOferta(
                negocio, "Oferta 1", "SOPORTE_TECNICO", "LUNES", "14:00", "18:00", "Computadoras");
        long oferta2 = crearOferta(
                negocio, "Oferta 2", "SOPORTE_TECNICO", "MARTES", "14:00", "18:00", "Computadoras");
        long oferta3 = crearOferta(
                negocio, "Oferta 3", "SOPORTE_TECNICO", "MIERCOLES", "14:00", "18:00", "Computadoras");
        long oferta4 = crearOferta(
                negocio, "Oferta 4", "SOPORTE_TECNICO", "JUEVES", "14:00", "18:00", "Computadoras");

        long trabajoA1 = trabajoTerminado(postulacionAceptada(oferta1, estudianteA));
        calificar(trabajoA1, "ESTUDIANTE", "2026-12", 4);
        calificar(trabajoA1, "EMPLEADOR", "2026-12", 5);

        long trabajoA2 = trabajoTerminado(postulacionAceptada(oferta2, estudianteA));
        calificar(trabajoA2, "ESTUDIANTE", "2026-12", 4);
        calificar(trabajoA2, "EMPLEADOR", "2026-12", 3);

        long trabajoB = trabajoTerminado(postulacionAceptada(oferta3, estudianteB));
        calificar(trabajoB, "ESTUDIANTE", "2026-12", 5);
        calificar(trabajoB, "EMPLEADOR", "2026-12", 5);
        // El estudiante calificó otro periodo, pero el negocio todavía no: no es visible.
        calificar(trabajoB, "ESTUDIANTE", "2027-01", 1);

        trabajoEnCurso(postulacionAceptada(oferta4, estudianteC));

        // Otro negocio con una calificación baja no debe afectar el promedio de este.
        long otroNegocio = crearNegocio("Otra Librería", "La Gasca");
        long ofertaAjena = crearOferta(
                otroNegocio, "Oferta ajena", "SOPORTE_TECNICO", "VIERNES", "14:00", "18:00",
                "Computadoras");
        long trabajoAjeno = trabajoTerminado(postulacionAceptada(ofertaAjena, estudianteA));
        calificar(trabajoAjeno, "ESTUDIANTE", "2026-12", 1);
        calificar(trabajoAjeno, "EMPLEADOR", "2026-12", 1);

        verNegocio(sesionEstudiante, negocio)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nota.promedio").value(4.3))
                .andExpect(jsonPath("$.nota.cantidad").value(3))
                .andExpect(jsonPath("$.estudiantesQueTrabajaron").value(2));

        verMiNegocio(sesionNegocio)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.negocio.nota.promedio").value(4.3))
                .andExpect(jsonPath("$.negocio.nota.cantidad").value(3))
                .andExpect(jsonPath("$.negocio.estudiantesQueTrabajaron").value(2));

        String sesionOtroNegocio = sesionDe(otroNegocio, Rol.EMPLEADOR);
        verNegocio(sesionEstudiante, otroNegocio)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nota.promedio").value(1.0))
                .andExpect(jsonPath("$.nota.cantidad").value(1))
                .andExpect(jsonPath("$.estudiantesQueTrabajaron").value(1));
        verMiNegocio(sesionOtroNegocio)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.negocio.nota.promedio").value(1.0))
                .andExpect(jsonPath("$.negocio.nota.cantidad").value(1));
    }

    private ResultActions verMiNegocio(String sesion) throws Exception {
        return mockMvc.perform(get("/negocios/yo")
                .header(HttpHeaders.AUTHORIZATION, sesion));
    }

    private ResultActions verNegocio(String sesion, long negocioId) throws Exception {
        return mockMvc.perform(get("/negocios/" + negocioId)
                .header(HttpHeaders.AUTHORIZATION, sesion));
    }

    private ResultActions guardar(String sesion, Object cuerpo) throws Exception {
        return mockMvc.perform(put("/negocios/yo")
                .header(HttpHeaders.AUTHORIZATION, sesion)
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(cuerpo)));
    }

    private List<String> rasgosDe(long negocioId, String tipo) {
        return jdbcTemplate.queryForList("""
                SELECT valor FROM cuentas.negocio_rasgo
                WHERE negocio_id = ? AND tipo = ?
                ORDER BY valor
                """, String.class, negocioId, tipo);
    }

    private long postulacionAceptada(long ofertaId, long estudianteId) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO postulaciones.postulacion (
                    oferta_id, estudiante_id, estado, afinidad_total, afinidad_habilidades,
                    afinidad_experiencia, afinidad_cercania, afinidad_gustos
                )
                VALUES (?, ?, 'ACEPTADA', 81, 40, 12, 19, 10)
                RETURNING id
                """, Long.class, ofertaId, estudianteId);
    }

    private long trabajoTerminado(long postulacionId) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO postulaciones.trabajo (postulacion_id, estado, iniciado_en, terminado_en)
                VALUES (?, 'TERMINADO', now(), now())
                RETURNING id
                """, Long.class, postulacionId);
    }

    private long trabajoEnCurso(long postulacionId) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO postulaciones.trabajo (postulacion_id, estado, iniciado_en)
                VALUES (?, 'EN_CURSO', now())
                RETURNING id
                """, Long.class, postulacionId);
    }

    private void calificar(long trabajoId, String autor, String periodo, int nota) {
        jdbcTemplate.update("""
                INSERT INTO postulaciones.calificacion (trabajo_id, autor, periodo, nota)
                VALUES (?, ?, ?, ?)
                """, trabajoId, autor, periodo, nota);
    }

    private static Map<String, Object> negocioValido() {
        return negocio(
                "  Librería El Portal  ",
                "Librería",
                "La Floresta",
                List.of("Computadoras", "Inventario"),
                List.of("EXPLICA_AL_INICIO", "TRANQUILO", "ENSENA_DESDE_CERO",
                        "HORARIO_CONVERSABLE", "EN_EQUIPO"),
                List.of("FALTAR_EN_EXAMENES", "DA_ALMUERZO"),
                "  Calle de ejemplo N24-10  ",
                List.of("IDENTIDAD"));
    }

    private static Map<String, Object> negocio(
            String nombreNegocio,
            String tipo,
            String barrio,
            List<String> buscaAyudaEn,
            List<String> estilos,
            List<String> promesas,
            String direccion,
            List<String> pideRevisionDe) {
        Map<String, Object> negocio = new LinkedHashMap<>();
        negocio.put("nombreNegocio", nombreNegocio);
        negocio.put("tipo", tipo);
        negocio.put("barrio", barrio);
        negocio.put("buscaAyudaEn", buscaAyudaEn);
        negocio.put("estilos", estilos);
        negocio.put("promesas", promesas);
        negocio.put("direccion", direccion);
        negocio.put("pideRevisionDe", pideRevisionDe);
        return negocio;
    }
}
