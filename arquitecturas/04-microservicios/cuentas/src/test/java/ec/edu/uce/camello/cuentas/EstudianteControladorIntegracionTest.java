package ec.edu.uce.camello.cuentas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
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
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.ResultActions;

import ec.edu.uce.camello.CuentasAplicacion;
import ec.edu.uce.camello.cuentas.dominio.Rol;
import ec.edu.uce.pruebas.ConfiguracionDeCuentasDePrueba;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** CAM-20: perfil del estudiante, horario válido, privacidad del sector y nota visible. */
@ActiveProfiles("test")
@SpringBootTest(
        classes = {CuentasAplicacion.class, ConfiguracionDeCuentasDePrueba.class},
        properties = {
                "camello.cuentas.directorio-fotos=target/fotos-de-prueba",
                "camello.correo.archivo=target/correo-de-prueba/bandeja.log"
        })
class EstudianteControladorIntegracionTest extends IntegracionDeCuentasBase {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private CuentaRepositorio cuentas;

    @Test
    void devuelveLaCuentaConPerfilNullYNotaVacia() throws Exception {
        long estudiante = crearCuenta(Rol.ESTUDIANTE, "Ana Pérez");
        String sesion = sesionDe(estudiante, Rol.ESTUDIANTE);

        ver(sesion)
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value((int) estudiante))
                .andExpect(jsonPath("$.rol").value("ESTUDIANTE"))
                .andExpect(jsonPath("$.nombre").value("Ana Pérez"))
                .andExpect(jsonPath("$.correo", endsWith("@uce.edu.ec")))
                .andExpect(jsonPath("$.correoVerificado").value(true))
                .andExpect(jsonPath("$.fotoUrl").value("/fotos/prueba.png"))
                .andExpect(jsonPath("$.perfil").isEmpty())
                .andExpect(jsonPath("$.nota.promedio").isEmpty())
                .andExpect(jsonPath("$.nota.cantidad").value(0));

        assertThat(cuentas.perfilCompleto(estudiante, Rol.ESTUDIANTE)).isFalse();
    }

    @Test
    void exigeSesionYQueLaCuentaSeaDeEstudiante() throws Exception {
        long estudiante = crearCuenta(Rol.ESTUDIANTE, "Ana Pérez");
        long empleador = crearCuenta(Rol.EMPLEADOR, "Raúl Mena");
        String sesionEstudiante = sesionDe(estudiante, Rol.ESTUDIANTE);
        String sesionEmpleador = sesionDe(empleador, Rol.EMPLEADOR);

        mockMvc.perform(get("/estudiantes/yo"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("SIN_SESION"));
        mockMvc.perform(put("/estudiantes/yo")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("SIN_SESION"));

        ver(sesionEmpleador)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("SIN_PERMISO"));
        guardar(sesionEmpleador, perfilValido("La Floresta"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("SIN_PERMISO"));

        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM estudiante WHERE cuenta_id = ? AND carrera IS NOT NULL",
                Integer.class, empleador)).isZero();
        ver(sesionEstudiante).andExpect(status().isOk());
    }

    @Test
    void guardaElPerfilYLoDevuelveConElSectorAlDueno() throws Exception {
        long estudiante = crearCuenta(Rol.ESTUDIANTE, "Ana Pérez");
        String sesion = sesionDe(estudiante, Rol.ESTUDIANTE);
        assertThat(cuentas.perfilCompleto(estudiante, Rol.ESTUDIANTE)).isFalse();

        guardar(sesion, perfilValido("La Floresta"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value((int) estudiante))
                .andExpect(jsonPath("$.perfil.carrera").value("Sistemas de Información"))
                .andExpect(jsonPath("$.perfil.semestre").value(7))
                .andExpect(jsonPath("$.perfil.fechaNacimiento").value("2004-05-10"))
                .andExpect(jsonPath("$.perfil.habilidades",
                        contains("Computadoras", "Páginas web", "Excel")))
                .andExpect(jsonPath("$.perfil.sector").value("La Floresta"))
                .andExpect(jsonPath("$.perfil.clases.length()").value(2))
                .andExpect(jsonPath("$.perfil.clases[0].dia").value("LUNES"))
                .andExpect(jsonPath("$.perfil.clases[0].desde").value("08:00"))
                .andExpect(jsonPath("$.perfil.clases[0].hasta").value("10:00"))
                .andExpect(jsonPath("$.perfil.clases[0].materia").value("Programación Web"))
                .andExpect(jsonPath("$.perfil.clases[1].desde").value("10:00"))
                .andExpect(jsonPath("$.perfil.clases[1].hasta").value("12:00"))
                .andExpect(jsonPath("$.perfil.clases[1].materia").value("Bases de Datos"))
                .andExpect(jsonPath("$.perfil.elecciones",
                        contains("ARREGLAR", "ENSENAR", "CREAR", "ORGANIZAR", "ATENDER", "ARREGLAR")))
                .andExpect(jsonPath("$.nota.cantidad").value(0));

        assertThat(cuentas.perfilCompleto(estudiante, Rol.ESTUDIANTE)).isTrue();
        assertThat(jdbc.queryForObject(
                "SELECT sector FROM estudiante WHERE cuenta_id = ?", String.class, estudiante))
                .isEqualTo("La Floresta");
        assertThat(jdbc.queryForObject(
                "SELECT semestre FROM estudiante WHERE cuenta_id = ?", Integer.class, estudiante))
                .isEqualTo(7);
        assertThat(jdbc.queryForObject(
                "SELECT fecha_nacimiento::text FROM estudiante WHERE cuenta_id = ?",
                String.class, estudiante)).isEqualTo("2004-05-10");
        assertThat(jdbc.queryForList("""
                SELECT habilidad FROM estudiante_habilidad WHERE estudiante_id = ? ORDER BY orden
                """, String.class, estudiante))
                .containsExactly("Computadoras", "Páginas web", "Excel");
        assertThat(jdbc.queryForList("""
                SELECT gusto FROM eleccion WHERE estudiante_id = ? ORDER BY ronda
                """, String.class, estudiante))
                .containsExactly("ARREGLAR", "ENSENAR", "CREAR", "ORGANIZAR", "ATENDER", "ARREGLAR");
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM clase WHERE estudiante_id = ?", Integer.class, estudiante))
                .isEqualTo(2);

        ver(sesion)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.perfil.sector").value("La Floresta"))
                .andExpect(jsonPath("$.perfil.clases.length()").value(2))
                .andExpect(jsonPath("$.perfil.habilidades",
                        contains("Computadoras", "Páginas web", "Excel")));
    }

    @Test
    void noGuardaUnHorarioInvalidoYConservaElPerfilAnterior() throws Exception {
        long estudiante = crearCuenta(Rol.ESTUDIANTE, "Ana Pérez");
        String sesion = sesionDe(estudiante, Rol.ESTUDIANTE);

        Map<String, Object> conCruce = perfilValido("La Floresta");
        conCruce.put("clases", List.of(
                clase("LUNES", "08:00", "10:00", "Programación Web"),
                clase("LUNES", "09:00", "11:00", "Bases de Datos")));
        guardar(sesion, conCruce)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.campos[0].campo").value("clases"))
                .andExpect(jsonPath("$.campos[0].mensaje", containsString("se cruza")));

        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM estudiante WHERE cuenta_id = ? AND carrera IS NOT NULL",
                Integer.class, estudiante)).isZero();
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM estudiante_habilidad WHERE estudiante_id = ?",
                Integer.class, estudiante)).isZero();
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM clase WHERE estudiante_id = ?", Integer.class, estudiante))
                .isZero();
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM eleccion WHERE estudiante_id = ?", Integer.class, estudiante))
                .isZero();

        guardar(sesion, perfilValido("La Floresta")).andExpect(status().isOk());

        Map<String, Object> conRangoInvalido = perfil(
                "Pedagogía",
                3,
                "2003-01-15",
                List.of("Otra", "Habilidad"),
                null,
                List.of(clase("MARTES", "10:00", "10:00", "Clase que no avanza")),
                List.of("ENSENAR", "ENSENAR", "ORGANIZAR", "CREAR", "ATENDER", "CREAR"));
        guardar(sesion, conRangoInvalido)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.campos[0].campo").value("clases"))
                .andExpect(jsonPath("$.campos[0].mensaje", containsString("empezar antes de terminar")));

        ver(sesion)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.perfil.carrera").value("Sistemas de Información"))
                .andExpect(jsonPath("$.perfil.habilidades",
                        contains("Computadoras", "Páginas web", "Excel")))
                .andExpect(jsonPath("$.perfil.sector").value("La Floresta"))
                .andExpect(jsonPath("$.perfil.clases.length()").value(2))
                .andExpect(jsonPath("$.perfil.clases[0].materia").value("Programación Web"));
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM clase WHERE estudiante_id = ?", Integer.class, estudiante))
                .isEqualTo(2);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM estudiante_habilidad WHERE estudiante_id = ?",
                Integer.class, estudiante)).isEqualTo(3);
    }

    @Test
    void rechazaElCaracterNuloEnHabilidadesYMateriaYNoGuardaElPerfil() throws Exception {
        long estudiante = crearCuenta(Rol.ESTUDIANTE, "Ana Pérez");
        String sesion = sesionDe(estudiante, Rol.ESTUDIANTE);
        String nulo = "\0";

        Map<String, Object> conHabilidadNula = perfilValido("La Floresta");
        conHabilidadNula.put("habilidades", List.of("Computa" + nulo + "doras", "Excel"));
        guardar(sesion, conHabilidadNula)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.campos[0].campo").value("habilidades"))
                .andExpect(jsonPath("$.campos[0].mensaje")
                        .value("El texto contiene un carácter no permitido."));
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM estudiante WHERE cuenta_id = ? AND carrera IS NOT NULL",
                Integer.class, estudiante)).isZero();
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM estudiante_habilidad WHERE estudiante_id = ?",
                Integer.class, estudiante)).isZero();
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM clase WHERE estudiante_id = ?", Integer.class, estudiante)).isZero();
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM eleccion WHERE estudiante_id = ?", Integer.class, estudiante)).isZero();

        guardar(sesion, perfilValido("La Floresta")).andExpect(status().isOk());

        Map<String, Object> conMateriaNula = perfilValido("La Floresta");
        conMateriaNula.put("habilidades", List.of("Lectura", "Matemática"));
        conMateriaNula.put("clases", List.of(
                clase("LUNES", "08:00", "10:00", "Programa" + nulo + "ción Web")));
        guardar(sesion, conMateriaNula)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.campos[0].campo").value("clases"))
                .andExpect(jsonPath("$.campos[0].mensaje")
                        .value("El texto contiene un carácter no permitido."));

        ver(sesion)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.perfil.habilidades",
                        contains("Computadoras", "Páginas web", "Excel")))
                .andExpect(jsonPath("$.perfil.clases[0].materia").value("Programación Web"));
        assertThat(jdbc.queryForList(
                "SELECT habilidad FROM estudiante_habilidad WHERE estudiante_id = ? ORDER BY orden",
                String.class, estudiante))
                .containsExactly("Computadoras", "Páginas web", "Excel");
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM clase WHERE estudiante_id = ?", Integer.class, estudiante))
                .isEqualTo(2);
    }

    @Test
    void noGuardaEleccionesQueRepitenUnGustoMasDeLoQueApareceEnElJuego() throws Exception {
        long estudiante = crearCuenta(Rol.ESTUDIANTE, "Ana Pérez");
        String sesion = sesionDe(estudiante, Rol.ESTUDIANTE);

        Map<String, Object> repetido = perfilValido("La Floresta");
        repetido.put("elecciones", List.of(
                "ARREGLAR", "ARREGLAR", "ARREGLAR", "ARREGLAR", "ARREGLAR", "ARREGLAR"));
        guardar(sesion, repetido)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.campos[0].campo").value("elecciones"));
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM estudiante WHERE cuenta_id = ? AND carrera IS NOT NULL",
                Integer.class, estudiante)).isZero();
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM eleccion WHERE estudiante_id = ?",
                Integer.class, estudiante)).isZero();

        guardar(sesion, perfilValido("La Floresta")).andExpect(status().isOk());

        Map<String, Object> otraVez = perfilValido("La Floresta");
        otraVez.put("elecciones", List.of(
                "ENSENAR", "ENSENAR", "ENSENAR", "CREAR", "ORGANIZAR", "ATENDER"));
        guardar(sesion, otraVez)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.campos[0].campo").value("elecciones"));
        ver(sesion)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.perfil.elecciones",
                        contains("ARREGLAR", "ENSENAR", "CREAR", "ORGANIZAR", "ATENDER", "ARREGLAR")));
    }

    @Test
    void reemplazaHabilidadesClasesYEleccionesYQuitaElSector() throws Exception {
        long estudiante = crearCuenta(Rol.ESTUDIANTE, "Ana Pérez");
        String sesion = sesionDe(estudiante, Rol.ESTUDIANTE);
        guardar(sesion, perfilValido("La Floresta")).andExpect(status().isOk());

        Map<String, Object> segundo = perfil(
                "Pedagogía",
                3,
                "2003-01-15",
                List.of("Dar clases", "Lectura"),
                null,
                List.of(clase("MARTES", "14:00", "16:00", null)),
                List.of("ENSENAR", "ENSENAR", "ORGANIZAR", "CREAR", "ATENDER", "CREAR"));
        segundo.remove("sector");

        guardar(sesion, segundo)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.perfil.carrera").value("Pedagogía"))
                .andExpect(jsonPath("$.perfil.semestre").value(3))
                .andExpect(jsonPath("$.perfil.fechaNacimiento").value("2003-01-15"))
                .andExpect(jsonPath("$.perfil.habilidades", contains("Dar clases", "Lectura")))
                .andExpect(jsonPath("$.perfil.sector").isEmpty())
                .andExpect(jsonPath("$.perfil.clases.length()").value(1))
                .andExpect(jsonPath("$.perfil.clases[0].dia").value("MARTES"))
                .andExpect(jsonPath("$.perfil.clases[0].desde").value("14:00"))
                .andExpect(jsonPath("$.perfil.clases[0].hasta").value("16:00"))
                .andExpect(jsonPath("$.perfil.clases[0].materia").doesNotExist())
                .andExpect(content().string(not(containsString("\"materia\""))))
                .andExpect(jsonPath("$.perfil.elecciones",
                        contains("ENSENAR", "ENSENAR", "ORGANIZAR", "CREAR", "ATENDER", "CREAR")));

        assertThat(jdbc.queryForList("""
                SELECT habilidad FROM estudiante_habilidad WHERE estudiante_id = ? ORDER BY orden
                """, String.class, estudiante))
                .containsExactly("Dar clases", "Lectura");
        assertThat(jdbc.queryForList("""
                SELECT gusto FROM eleccion WHERE estudiante_id = ? ORDER BY ronda
                """, String.class, estudiante))
                .containsExactly("ENSENAR", "ENSENAR", "ORGANIZAR", "CREAR", "ATENDER", "CREAR");
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM clase WHERE estudiante_id = ?", Integer.class, estudiante))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT materia FROM clase WHERE estudiante_id = ?", String.class, estudiante))
                .isNull();
        assertThat(jdbc.queryForObject(
                "SELECT sector FROM estudiante WHERE cuenta_id = ?", String.class, estudiante))
                .isNull();

        ver(sesion)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.perfil.clases[0].materia").doesNotExist())
                .andExpect(content().string(not(containsString("\"materia\""))));
    }

    @Test
    void rechazaCuerpoVacioConLosCamposObligatorios() throws Exception {
        long estudiante = crearCuenta(Rol.ESTUDIANTE, "Ana Pérez");
        String sesion = sesionDe(estudiante, Rol.ESTUDIANTE);

        String respuesta = mockMvc.perform(put("/estudiantes/yo")
                        .header(HttpHeaders.AUTHORIZATION, sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        JsonNode campos = JSON.readTree(respuesta).get("campos");
        List<String> nombres = new ArrayList<>();
        campos.forEach(campo -> nombres.add(campo.get("campo").asString()));
        assertThat(nombres).containsExactlyInAnyOrder(
                "carrera", "semestre", "fechaNacimiento",
                "habilidades", "clases", "elecciones");
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM estudiante WHERE cuenta_id = ? AND carrera IS NOT NULL",
                Integer.class, estudiante)).isZero();

        mockMvc.perform(put("/estudiantes/yo")
                        .header(HttpHeaders.AUTHORIZATION, sesion)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"));
    }

    @Test
    void elSectorPrivadoSoloLoVeElDuenoYElPerfilInternoDeEmparejamiento() throws Exception {
        long estudiante = crearCuenta(Rol.ESTUDIANTE, "Dani Privada");
        String sesionEstudiante = sesionDe(estudiante, Rol.ESTUDIANTE);
        guardar(sesionEstudiante, perfilValido("La Floresta")).andExpect(status().isOk());

        ver(sesionEstudiante)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.perfil.sector").value("La Floresta"));

        mockMvc.perform(get("/interno/estudiantes/{id}/perfil", estudiante))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sector").value("La Floresta"));

        mockMvc.perform(get("/interno/estudiantes/{id}/postulante", estudiante))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Dani Privada"))
                .andExpect(content().string(not(containsString("La Floresta"))))
                .andExpect(content().string(not(containsString("sector"))));
    }

    @Test
    void muestraLaNotaVisibleConocidaDelEstudianteCuandoPostulacionesNoResponde() throws Exception {
        long estudiante = crearCuenta(Rol.ESTUDIANTE, "Dani Paredes");
        String sesion = sesionDe(estudiante, Rol.ESTUDIANTE);
        guardar(sesion, perfilValido("La Floresta")).andExpect(status().isOk());

        ver(sesion)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nota.promedio").isEmpty())
                .andExpect(jsonPath("$.nota.cantidad").value(0));

        jdbc.update("""
                INSERT INTO nota_conocida (tipo, id, promedio, cantidad)
                VALUES ('ESTUDIANTE', ?, 4.0, 1)
                """, estudiante);
        ver(sesion)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nota.promedio").value(4.0))
                .andExpect(jsonPath("$.nota.cantidad").value(1));
    }

    private ResultActions ver(String sesion) throws Exception {
        return mockMvc.perform(get("/estudiantes/yo")
                .header(HttpHeaders.AUTHORIZATION, sesion));
    }

    private ResultActions guardar(String sesion, Object cuerpo) throws Exception {
        return mockMvc.perform(put("/estudiantes/yo")
                .header(HttpHeaders.AUTHORIZATION, sesion)
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(cuerpo)));
    }

    private static Map<String, Object> perfilValido(String sector) {
        return perfil(
                "Sistemas de Información",
                7,
                "2004-05-10",
                List.of("Computadoras", "Páginas web", "Excel"),
                sector,
                List.of(
                        clase("LUNES", "08:00", "10:00", "Programación Web"),
                        clase("LUNES", "10:00", "12:00", "Bases de Datos")),
                List.of("ARREGLAR", "ENSENAR", "CREAR", "ORGANIZAR", "ATENDER", "ARREGLAR"));
    }

    private static Map<String, Object> perfil(
            String carrera,
            Integer semestre,
            String fechaNacimiento,
            List<String> habilidades,
            String sector,
            List<Map<String, Object>> clases,
            List<String> elecciones) {
        Map<String, Object> perfil = new LinkedHashMap<>();
        perfil.put("carrera", carrera);
        perfil.put("semestre", semestre);
        perfil.put("fechaNacimiento", fechaNacimiento);
        perfil.put("habilidades", habilidades);
        perfil.put("sector", sector);
        perfil.put("clases", clases);
        perfil.put("elecciones", elecciones);
        return perfil;
    }

    private static Map<String, Object> clase(
            String dia, String desde, String hasta, String materia) {
        Map<String, Object> clase = new LinkedHashMap<>();
        clase.put("dia", dia);
        clase.put("desde", desde);
        clase.put("hasta", hasta);
        if (materia != null) {
            clase.put("materia", materia);
        }
        return clase;
    }
}
