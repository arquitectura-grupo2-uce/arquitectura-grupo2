package ec.edu.uce.pruebas;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import ec.edu.uce.camello.CamelloApplication;
import ec.edu.uce.camello.cuentas.dominio.Rol;
import ec.edu.uce.camello.cuentas.seguridad.TokensDeSesion;

/** Crea estudiantes, negocios y ofertas para una prueba. Al terminar, todo se deshace. */
@SpringBootTest(classes = CamelloApplication.class)
@Transactional
public abstract class PruebaConDatos {

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    @Autowired
    private TokensDeSesion tokens;

    @Autowired
    private WebApplicationContext contexto;

    protected MockMvc mockMvc;

    @BeforeEach
    void prepararPeticiones() {
        mockMvc = MockMvcBuilders.webAppContextSetup(contexto).build();
    }

    protected long crearCuenta(Rol rol, String nombre) {
        long cuentaId = jdbcTemplate.queryForObject("""
                INSERT INTO cuentas.cuenta (rol, nombre, correo, correo_verificado, foto_url)
                VALUES (?, ?, ?, true, '/fotos/prueba.png')
                RETURNING id
                """, Long.class, rol.name(), nombre, UUID.randomUUID() + "@uce.edu.ec");
        String tabla = rol == Rol.ESTUDIANTE ? "estudiante" : "negocio";
        jdbcTemplate.update("INSERT INTO cuentas." + tabla + " (cuenta_id) VALUES (?)", cuentaId);
        return cuentaId;
    }

    /** Dani, el estudiante de los ejemplos resueltos del contrato. */
    protected long crearADani() {
        long dani = crearCuenta(Rol.ESTUDIANTE, "Dani Paredes");
        completarPerfil(dani, List.of("Computadoras", "Páginas web", "Excel", "Bases de datos"));
        jdbcTemplate.update("""
                INSERT INTO emparejamiento.experiencia (estudiante_id, categoria, cantidad)
                VALUES (?, 'SOPORTE_TECNICO', 1)
                """, dani);
        return dani;
    }

    protected void completarPerfil(long estudianteId, List<String> habilidades) {
        jdbcTemplate.update("""
                UPDATE cuentas.estudiante
                SET carrera = 'Sistemas de Información', semestre = 7, fecha_nacimiento = '2004-05-10'
                WHERE cuenta_id = ?
                """, estudianteId);
        for (int i = 0; i < habilidades.size(); i++) {
            jdbcTemplate.update("""
                    INSERT INTO cuentas.estudiante_habilidad (estudiante_id, habilidad, orden) VALUES (?, ?, ?)
                    """, estudianteId, habilidades.get(i), i + 1);
        }
        List<String> elecciones = List.of("ARREGLAR", "ARREGLAR", "ARREGLAR", "CREAR", "ORGANIZAR", "ATENDER");
        for (int i = 0; i < elecciones.size(); i++) {
            jdbcTemplate.update("""
                    INSERT INTO cuentas.eleccion (estudiante_id, ronda, gusto) VALUES (?, ?, ?)
                    """, estudianteId, i + 1, elecciones.get(i));
        }
    }

    protected void ponerSector(long estudianteId, String sector) {
        jdbcTemplate.update("UPDATE cuentas.estudiante SET sector = ? WHERE cuenta_id = ?", sector, estudianteId);
    }

    protected void agregarClase(long estudianteId, String dia, String desde, String hasta, String materia) {
        jdbcTemplate.update("""
                INSERT INTO cuentas.clase (estudiante_id, dia, desde, hasta, materia)
                VALUES (?, ?, ?::time, ?::time, ?)
                """, estudianteId, dia, desde, hasta, materia);
    }

    protected long crearNegocio(String nombre, String barrio) {
        long negocio = crearCuenta(Rol.EMPLEADOR, "Raúl Mena");
        jdbcTemplate.update("""
                UPDATE cuentas.negocio
                SET nombre = ?, tipo = 'Librería', barrio = ?, direccion = 'Calle de Prueba N12-34'
                WHERE cuenta_id = ?
                """, nombre, barrio, negocio);
        return negocio;
    }

    protected long crearOferta(
            long negocioId, String titulo, String categoria, String dia, String desde, String hasta,
            String... habilidades) {
        return insertarOferta(negocioId, titulo, categoria, "SEMANAL", dia, null, desde, hasta, habilidades);
    }

    protected long crearOfertaDeUnDia(
            long negocioId, String titulo, String categoria, String fecha, String desde, String hasta,
            String... habilidades) {
        return insertarOferta(negocioId, titulo, categoria, "UNICO", null, fecha, desde, hasta, habilidades);
    }

    private long insertarOferta(
            long negocioId, String titulo, String categoria, String tipo, String dia, String fecha,
            String desde, String hasta, String... habilidades) {
        long oferta = jdbcTemplate.queryForObject("""
                INSERT INTO ofertas.oferta (
                    negocio_id, titulo, descripcion, categoria, tipo_turno, dia, fecha,
                    desde, hasta, pago_por_dia, forma_de_pago
                )
                VALUES (?, ?, 'Oferta creada para una prueba.', ?, ?, ?, ?::date, ?::time, ?::time, 15, 'EFECTIVO')
                RETURNING id
                """, Long.class, negocioId, titulo, categoria, tipo, dia, fecha, desde, hasta);
        for (int i = 0; i < habilidades.length; i++) {
            jdbcTemplate.update("""
                    INSERT INTO ofertas.oferta_habilidad (oferta_id, habilidad, orden) VALUES (?, ?, ?)
                    """, oferta, habilidades[i], i + 1);
        }
        return oferta;
    }

    /** Devuelve la cabecera Authorization de una sesión abierta para esa cuenta. */
    protected String sesionDe(long cuentaId, Rol rol) {
        Instant ahora = Instant.now();
        long sesionId = jdbcTemplate.queryForObject("""
                INSERT INTO cuentas.sesion (cuenta_id, token_renovacion_hash, creada_en, vence_en)
                VALUES (?, ?, ?, ?)
                RETURNING id
                """, Long.class, cuentaId, UUID.randomUUID().toString(),
                OffsetDateTime.ofInstant(ahora, ZoneOffset.UTC),
                OffsetDateTime.ofInstant(ahora.plusSeconds(3600), ZoneOffset.UTC));
        return "Bearer " + tokens.emitirAcceso(cuentaId, sesionId, rol, ahora).token();
    }
}
