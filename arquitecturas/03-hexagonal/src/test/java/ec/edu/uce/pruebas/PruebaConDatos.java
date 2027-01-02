package ec.edu.uce.pruebas;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import ec.edu.uce.camello.CamelloApplication;
import ec.edu.uce.camello.cuentas.SesionRepositorio;
import ec.edu.uce.camello.cuentas.seguridad.TokensDeSesion;
import ec.edu.uce.camello.dominio.cuentas.Rol;

/** Crea estudiantes, negocios y ofertas para una prueba y limpia los cuatro esquemas al inicio. */
@SpringBootTest(classes = CamelloApplication.class)
@ActiveProfiles("test")
public abstract class PruebaConDatos {

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    @Autowired
    @Qualifier("jdbcOfertas")
    protected JdbcTemplate jdbcOfertas;

    @Autowired
    @Qualifier("jdbcEmparejamiento")
    protected JdbcTemplate jdbcEmparejamiento;

    @Autowired
    @Qualifier("jdbcPostulaciones")
    protected JdbcTemplate jdbcPostulaciones;

    @Autowired
    private SesionRepositorio sesiones;

    @Autowired
    private TokensDeSesion tokens;

    @Autowired
    private WebApplicationContext contexto;

    protected MockMvc mockMvc;

    @BeforeEach
    void prepararPeticiones() {
        ApoyoDePruebas.limpiar(
                jdbcTemplate, jdbcOfertas, jdbcEmparejamiento, jdbcPostulaciones);
        mockMvc = MockMvcBuilders.webAppContextSetup(contexto).build();
    }

    protected long crearCuenta(Rol rol, String nombre) {
        long cuentaId = jdbcTemplate.queryForObject("""
                INSERT INTO cuenta (rol, nombre, correo, correo_verificado, foto_url)
                VALUES (?, ?, ?, true, '/fotos/prueba.png')
                RETURNING id
                """, Long.class, rol.name(), nombre, UUID.randomUUID() + "@uce.edu.ec");
        String tabla = rol == Rol.ESTUDIANTE ? "estudiante" : "negocio";
        jdbcTemplate.update("INSERT INTO " + tabla + " (cuenta_id) VALUES (?)", cuentaId);
        return cuentaId;
    }

    /** Dani, el estudiante de los ejemplos resueltos del contrato. */
    protected long crearADani() {
        long dani = crearCuenta(Rol.ESTUDIANTE, "Dani Paredes");
        completarPerfil(dani, List.of("Computadoras", "Páginas web", "Excel", "Bases de datos"));
        jdbcEmparejamiento.update("""
                INSERT INTO experiencia (estudiante_id, categoria, cantidad)
                VALUES (?, 'SOPORTE_TECNICO', 1)
                ON CONFLICT (estudiante_id, categoria) DO UPDATE SET cantidad = 1
                """, dani);
        return dani;
    }

    protected void completarPerfil(long estudianteId, List<String> habilidades) {
        jdbcTemplate.update("""
                UPDATE estudiante
                SET carrera = 'Sistemas de Información', semestre = 7, fecha_nacimiento = '2004-05-10'
                WHERE cuenta_id = ?
                """, estudianteId);
        for (int i = 0; i < habilidades.size(); i++) {
            jdbcTemplate.update("""
                    INSERT INTO estudiante_habilidad (estudiante_id, habilidad, orden) VALUES (?, ?, ?)
                    """, estudianteId, habilidades.get(i), i + 1);
        }
        List<String> elecciones = List.of("ARREGLAR", "ARREGLAR", "ARREGLAR", "CREAR", "ORGANIZAR", "ATENDER");
        for (int i = 0; i < elecciones.size(); i++) {
            jdbcTemplate.update("""
                    INSERT INTO eleccion (estudiante_id, ronda, gusto) VALUES (?, ?, ?)
                    """, estudianteId, i + 1, elecciones.get(i));
        }
    }

    protected void ponerSector(long estudianteId, String sector) {
        jdbcTemplate.update("UPDATE estudiante SET sector = ? WHERE cuenta_id = ?", sector, estudianteId);
    }

    protected void agregarClase(long estudianteId, String dia, String desde, String hasta, String materia) {
        jdbcTemplate.update("""
                INSERT INTO clase (estudiante_id, dia, desde, hasta, materia)
                VALUES (?, ?, ?::time, ?::time, ?)
                """, estudianteId, dia, desde, hasta, materia);
    }

    protected long crearNegocio(String nombre, String barrio) {
        long negocio = crearCuenta(Rol.EMPLEADOR, "Raúl Mena");
        jdbcTemplate.update("""
                UPDATE negocio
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
        long ofertaId = jdbcOfertas.queryForObject("""
                INSERT INTO oferta (
                    negocio_id, titulo, descripcion, categoria, tipo_turno, dia, fecha,
                    desde, hasta, pago_por_dia, forma_de_pago
                )
                VALUES (?, ?, 'Oferta creada para una prueba.', ?, ?, ?, ?::date, ?::time, ?::time, 15, 'EFECTIVO')
                RETURNING id
                """, Long.class, negocioId, titulo, categoria, tipo, dia, fecha, desde, hasta);
        for (int i = 0; i < habilidades.length; i++) {
            jdbcOfertas.update("""
                    INSERT INTO oferta_habilidad (oferta_id, habilidad, orden) VALUES (?, ?, ?)
                    """, ofertaId, habilidades[i], i + 1);
        }
        return ofertaId;
    }

    protected void cerrarOfertaEnBase(long ofertaId) {
        jdbcOfertas.update("UPDATE oferta SET estado = 'CERRADA' WHERE id = ?", ofertaId);
    }

    protected void cerrarTodasLasOfertasEnBase() {
        jdbcOfertas.update("UPDATE oferta SET estado = 'CERRADA'");
    }

    protected String estadoDeOfertaEnBase(long ofertaId) {
        return jdbcOfertas.queryForList("SELECT estado FROM oferta WHERE id = ?", String.class, ofertaId)
                .stream().findFirst().orElse(null);
    }

    protected String fotoDeOfertaEnBase(long ofertaId) {
        List<String> resultados = jdbcOfertas.queryForList(
                "SELECT foto_url FROM oferta WHERE id = ?", String.class, ofertaId);
        return resultados.isEmpty() ? null : resultados.getFirst();
    }

    protected long contarOfertasDeNegocio(long negocioId) {
        Long total = jdbcOfertas.queryForObject(
                "SELECT count(*) FROM oferta WHERE negocio_id = ?", Long.class, negocioId);
        return total == null ? 0L : total;
    }

    protected List<String> habilidadesDeOfertaEnBase(long ofertaId) {
        return jdbcOfertas.queryForList("""
                SELECT habilidad FROM oferta_habilidad WHERE oferta_id = ? ORDER BY orden
                """, String.class, ofertaId);
    }

    protected List<String> tareasDeOfertaEnBase(long ofertaId) {
        return jdbcOfertas.queryForList("""
                SELECT descripcion FROM oferta_tarea WHERE oferta_id = ? ORDER BY orden
                """, String.class, ofertaId);
    }

    protected int contarBloquesOcupados(long estudianteId) {
        Integer total = jdbcEmparejamiento.queryForObject(
                "SELECT count(*) FROM bloque_ocupado WHERE estudiante_id = ?", Integer.class, estudianteId);
        return total == null ? 0 : total;
    }

    protected int experienciaEnBase(long estudianteId, String categoria) {
        return jdbcEmparejamiento.queryForList("""
                SELECT cantidad FROM experiencia WHERE estudiante_id = ? AND categoria = ?
                """, Integer.class, estudianteId, categoria)
                .stream().findFirst().orElse(0);
    }

    /** Devuelve la cabecera Authorization de una sesión abierta en PostgreSQL para esa cuenta. */
    protected String sesionDe(long cuentaId, Rol rol) {
        Instant ahora = Instant.now();
        long sesionId = sesiones.reservarId();
        sesiones.crear(
                sesionId,
                cuentaId,
                UUID.randomUUID().toString(),
                ahora,
                ahora.plusSeconds(3600));
        return "Bearer " + tokens.emitirAcceso(cuentaId, sesionId, rol, ahora).token();
    }
}
