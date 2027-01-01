package ec.edu.uce.camello.cuentas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import ec.edu.uce.camello.CuentasAplicacion;
import ec.edu.uce.camello.cuentas.dominio.Rol;

/** Endpoints internos para otros servicios: perfil, postulante, dirección, rol y locales. */
@ActiveProfiles("test")
@org.springframework.boot.test.context.SpringBootTest(classes = CuentasAplicacion.class)
class InternosControladorTest {

    @Autowired
    private WebApplicationContext contexto;

    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mockMvc;

    private long estudianteConPerfil;
    private long estudianteSinPerfil;
    private long negocioConPerfil;
    private long negocioSinPerfil;

    @BeforeEach
    void preparar() {
        mockMvc = MockMvcBuilders.webAppContextSetup(contexto).build();
        jdbc.update("DELETE FROM clase");
        jdbc.update("DELETE FROM estudiante_habilidad");
        jdbc.update("DELETE FROM eleccion");
        jdbc.update("DELETE FROM negocio_rasgo");
        jdbc.update("DELETE FROM negocio");
        jdbc.update("DELETE FROM estudiante");
        jdbc.update("DELETE FROM cuenta");

        estudianteConPerfil = cuenta("estudiante.con.perfil@uce.edu.ec", "Estudiante Con Perfil",
                Rol.ESTUDIANTE);
        jdbc.update("""
                INSERT INTO estudiante (cuenta_id, carrera, semestre, fecha_nacimiento, sector)
                VALUES (?, 'Sistemas de Información', 7, ?, 'La Gasca')
                """, estudianteConPerfil, LocalDate.of(2004, 5, 10));
        jdbc.update("INSERT INTO estudiante_habilidad (estudiante_id, habilidad, orden) VALUES (?, ?, 1)",
                estudianteConPerfil, "Computadoras");
        jdbc.update("INSERT INTO estudiante_habilidad (estudiante_id, habilidad, orden) VALUES (?, ?, 2)",
                estudianteConPerfil, "Páginas web");
        jdbc.update("""
                INSERT INTO clase (estudiante_id, dia, desde, hasta, materia)
                VALUES (?, 'LUNES', '08:00', '10:00', 'Programación Web')
                """, estudianteConPerfil);
        jdbc.update("INSERT INTO eleccion (estudiante_id, ronda, gusto) VALUES (?, 1, 'ARREGLAR')",
                estudianteConPerfil);

        estudianteSinPerfil = cuenta("estudiante.sin.perfil@uce.edu.ec", "Estudiante Sin Perfil",
                Rol.ESTUDIANTE);
        jdbc.update("INSERT INTO estudiante (cuenta_id) VALUES (?)", estudianteSinPerfil);

        negocioConPerfil = cuenta("negocio.con.perfil@ejemplo.com", "Negocio Con Perfil",
                Rol.EMPLEADOR);
        jdbc.update("""
                INSERT INTO negocio (cuenta_id, nombre, tipo, barrio, direccion)
                VALUES (?, 'Cafetería Central', 'Cafetería', 'La Gasca', 'Calle Principal N12-34')
                """, negocioConPerfil);

        negocioSinPerfil = cuenta("negocio.sin.perfil@ejemplo.com", "Negocio Sin Perfil",
                Rol.EMPLEADOR);
        jdbc.update("INSERT INTO negocio (cuenta_id) VALUES (?)", negocioSinPerfil);
    }

    private long cuenta(String correo, String nombre, Rol rol) {
        jdbc.update("""
                INSERT INTO cuenta (rol, nombre, correo, correo_verificado, foto_url)
                VALUES (?, ?, ?, true, '/fotos/prueba.png')
                """, rol.name(), nombre, correo);
        return jdbc.queryForObject("SELECT id FROM cuenta WHERE correo = ?", Long.class, correo);
    }

    @Test
    void devuelveElPerfilDelEstudianteConSuSectorPrivado() throws Exception {
        mockMvc.perform(get("/interno/estudiantes/{id}/perfil", estudianteConPerfil))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.carrera").value("Sistemas de Información"))
                .andExpect(jsonPath("$.sector").value("La Gasca"))
                .andExpect(jsonPath("$.habilidades", contains("Computadoras", "Páginas web")))
                .andExpect(jsonPath("$.clases.length()").value(1))
                .andExpect(jsonPath("$.clases[0].materia").value("Programación Web"))
                .andExpect(jsonPath("$.vecesPorGusto.ARREGLAR").value(1));
    }

    @Test
    void devuelve409CuandoElEstudianteNoCompletoElPerfil() throws Exception {
        mockMvc.perform(get("/interno/estudiantes/{id}/perfil", estudianteSinPerfil))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("PERFIL_INCOMPLETO"))
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void elPostulanteNuncaIncluyeElSector() throws Exception {
        mockMvc.perform(get("/interno/estudiantes/{id}/postulante", estudianteConPerfil))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value((int) estudianteConPerfil))
                .andExpect(jsonPath("$.nombre").value("Estudiante Con Perfil"))
                .andExpect(jsonPath("$.carrera").value("Sistemas de Información"))
                .andExpect(jsonPath("$.semestre").value(7))
                .andExpect(jsonPath("$.fotoUrl").value("/fotos/prueba.png"))
                .andExpect(jsonPath("$.habilidades", contains("Computadoras", "Páginas web")))
                .andExpect(content().string(not(containsString("La Gasca"))))
                .andExpect(content().string(not(containsString("sector"))));
    }

    @Test
    void devuelveLaDireccionDelNegocio() throws Exception {
        mockMvc.perform(get("/interno/negocios/{id}/direccion", negocioConPerfil))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.direccion").value("Calle Principal N12-34"));
    }

    @Test
    void devuelveElRolDeLaCuenta() throws Exception {
        mockMvc.perform(get("/interno/cuentas/{id}/rol", estudianteConPerfil))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("ESTUDIANTE"));
        mockMvc.perform(get("/interno/cuentas/{id}/rol", negocioConPerfil))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("EMPLEADOR"));
    }

    @Test
    void devuelveElLocalSoloCuandoElNegocioCompletoElPerfil() throws Exception {
        mockMvc.perform(get("/interno/negocios/{id}/local", negocioConPerfil))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Cafetería Central"))
                .andExpect(jsonPath("$.barrio").value("La Gasca"));

        mockMvc.perform(get("/interno/negocios/{id}/local", negocioSinPerfil))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NO_EXISTE"))
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void listaLosLocalesConNombreYBarrio() throws Exception {
        mockMvc.perform(get("/interno/negocios/locales"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("length()").value(1))
                .andExpect(jsonPath("$[0].negocioId").value((int) negocioConPerfil))
                .andExpect(jsonPath("$[0].nombre").value("Cafetería Central"))
                .andExpect(jsonPath("$[0].barrio").value("La Gasca"));
    }
}
