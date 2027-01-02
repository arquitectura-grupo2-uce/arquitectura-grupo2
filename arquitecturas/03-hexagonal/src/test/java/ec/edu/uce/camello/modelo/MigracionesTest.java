package ec.edu.uce.camello.modelo;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class MigracionesTest {

    @Autowired
    private Flyway flywayCuentas;

    @Autowired
    @Qualifier("flywayOfertas")
    private Flyway flywayOfertas;

    @Autowired
    @Qualifier("flywayEmparejamiento")
    private Flyway flywayEmparejamiento;

    @Autowired
    @Qualifier("flywayPostulaciones")
    private Flyway flywayPostulaciones;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    @Qualifier("jdbcOfertas")
    private JdbcTemplate jdbcOfertas;

    @Autowired
    @Qualifier("jdbcEmparejamiento")
    private JdbcTemplate jdbcEmparejamiento;

    @Autowired
    @Qualifier("jdbcPostulaciones")
    private JdbcTemplate jdbcPostulaciones;

    @Autowired
    private DataSource cuentasDataSource;

    @Test
    void todasLasMigracionesEstanAplicadasYSinPendientes() {
        assertThat(flywayCuentas.info().applied().length).isGreaterThanOrEqualTo(4);
        assertThat(flywayCuentas.info().pending()).isEmpty();
        assertThat(flywayOfertas.info().applied().length).isGreaterThanOrEqualTo(1);
        assertThat(flywayOfertas.info().pending()).isEmpty();
        assertThat(flywayEmparejamiento.info().applied().length).isGreaterThanOrEqualTo(1);
        assertThat(flywayEmparejamiento.info().pending()).isEmpty();
        assertThat(flywayPostulaciones.info().applied().length).isGreaterThanOrEqualTo(2);
        assertThat(flywayPostulaciones.info().pending()).isEmpty();

        assertThat(historialesExitosos(jdbcTemplate)).hasSizeGreaterThanOrEqualTo(4).containsOnly(true);
        assertThat(historialesExitosos(jdbcOfertas)).hasSizeGreaterThanOrEqualTo(1).containsOnly(true);
        assertThat(historialesExitosos(jdbcEmparejamiento)).hasSizeGreaterThanOrEqualTo(1).containsOnly(true);
        assertThat(historialesExitosos(jdbcPostulaciones)).hasSizeGreaterThanOrEqualTo(2).containsOnly(true);
    }

    @Test
    void creaLasTablasEnCadaEsquemaSinMezclarModulos() {
        List<String> tablasCuentas = tablasDeEsquema(jdbcTemplate);
        assertThat(tablasCuentas).contains(
                "cuenta", "estudiante", "clase", "estudiante_habilidad", "eleccion", "negocio",
                "negocio_rasgo", "codigo_ingreso", "sesion", "gusto", "categoria",
                "tipo_negocio", "barrio", "carrera", "habilidad", "carrera_habilidad");
        assertThat(tablasCuentas).doesNotContain(
                "oferta", "oferta_habilidad", "oferta_tarea",
                "postulacion", "trabajo", "calificacion", "calificacion_etiqueta",
                "horario_aceptado", "evento_saliente",
                "oferta_guardada", "bloque_ocupado", "experiencia", "trabajo_contado");

        List<String> tablasOfertas = tablasDeEsquema(jdbcOfertas);
        assertThat(tablasOfertas).containsExactlyInAnyOrder(
                "oferta", "oferta_habilidad", "oferta_tarea", "flyway_schema_history");

        List<String> tablasEmparejamiento = tablasDeEsquema(jdbcEmparejamiento);
        assertThat(tablasEmparejamiento).containsExactlyInAnyOrder(
                "oferta_guardada", "bloque_ocupado", "experiencia", "trabajo_contado",
                "flyway_schema_history");

        List<String> tablasPostulaciones = tablasDeEsquema(jdbcPostulaciones);
        assertThat(tablasPostulaciones).contains(
                "postulacion", "trabajo", "calificacion", "calificacion_etiqueta",
                "horario_aceptado", "evento_saliente");
    }

    @Test
    void cadaAccesoUsaSuEsquemaDePruebasYNoHayLlavesForaneasEntreEsquemas() {
        String esquemaCuentas = jdbcTemplate.queryForObject("SELECT current_schema()", String.class);
        String esquemaOfertas = jdbcOfertas.queryForObject("SELECT current_schema()", String.class);
        String esquemaEmparejamiento = jdbcEmparejamiento.queryForObject("SELECT current_schema()", String.class);
        String esquemaPostulaciones = jdbcPostulaciones.queryForObject("SELECT current_schema()", String.class);

        assertThat(esquemaCuentas).isEqualTo("hexagonal_pruebas_cuentas");
        assertThat(esquemaOfertas).isEqualTo("hexagonal_pruebas_ofertas");
        assertThat(esquemaEmparejamiento).isEqualTo("hexagonal_pruebas_emparejamiento");
        assertThat(esquemaPostulaciones).isEqualTo("hexagonal_pruebas_postulaciones");

        Integer fksCruzadas = jdbcTemplate.queryForObject("""
                SELECT count(*)
                FROM pg_constraint c
                JOIN pg_class origen ON origen.oid = c.conrelid
                JOIN pg_namespace ns_origen ON ns_origen.oid = origen.relnamespace
                JOIN pg_class destino ON destino.oid = c.confrelid
                JOIN pg_namespace ns_destino ON ns_destino.oid = destino.relnamespace
                WHERE c.contype = 'f'
                  AND ns_origen.nspname IN (?, ?, ?, ?)
                  AND ns_origen.nspname <> ns_destino.nspname
                """, Integer.class,
                esquemaCuentas, esquemaOfertas, esquemaEmparejamiento, esquemaPostulaciones);
        assertThat(fksCruzadas).isZero();
    }

    private static List<Boolean> historialesExitosos(JdbcTemplate jdbc) {
        return jdbc.queryForList(
                "SELECT success FROM flyway_schema_history WHERE installed_rank IS NOT NULL",
                Boolean.class);
    }

    private static List<String> tablasDeEsquema(JdbcTemplate jdbc) {
        return jdbc.queryForList("""
                SELECT table_name
                FROM information_schema.tables
                WHERE table_schema = current_schema() AND table_type = 'BASE TABLE'
                """, String.class);
    }

    @Test
    void cargaLosCatalogosFijosDelContrato() {
        assertThat(contar("carrera")).isEqualTo(8);
        assertThat(contar("categoria")).isEqualTo(9);
        assertThat(contar("gusto")).isEqualTo(5);
        assertThat(contar("barrio")).isEqualTo(21);
        assertThat(contar("tipo_negocio")).isEqualTo(9);

        Long apariciones = jdbcTemplate.queryForObject(
                "SELECT sum(apariciones_en_el_juego) FROM gusto", Long.class);
        assertThat(apariciones).isEqualTo(12L);
    }

    @Test
    void actualizaUnaBaseConDatosSinBorrarlos() {
        String esquema = "migracion_v4_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        JdbcTemplate vieja = new JdbcTemplate(cuentasDataSource);
        try {
            Flyway.configure()
                    .dataSource(cuentasDataSource)
                    .locations("classpath:db/cuentas")
                    .schemas(esquema)
                    .defaultSchema(esquema)
                    .createSchemas(true)
                    .target("3")
                    .load()
                    .migrate();

            vieja.update("INSERT INTO " + esquema + ".cuenta "
                    + "(id, rol, nombre, correo, correo_verificado, foto_url) VALUES "
                    + "(1, 'EMPLEADOR', 'Negocio de prueba', 'prueba@correo.ec', true, '/logo.png')");
            vieja.update("INSERT INTO " + esquema + ".negocio "
                    + "(cuenta_id, nombre, tipo, barrio, direccion) VALUES "
                    + "(1, 'Librería de prueba', 'Librería', 'La Gasca', 'Calle 1')");
            vieja.update("INSERT INTO " + esquema + ".barrio "
                    + "(nombre, latitud, longitud, km_desde_uce, orden) VALUES "
                    + "('Santa Clara', -0.2009742, -78.4972326, 0.79, 4)");

            Flyway.configure()
                    .dataSource(cuentasDataSource)
                    .locations("classpath:db/cuentas")
                    .schemas(esquema)
                    .defaultSchema(esquema)
                    .target("4")
                    .load()
                    .migrate();

            assertThat(vieja.queryForObject("SELECT count(*) FROM " + esquema + ".carrera", Integer.class)).isEqualTo(8);
            assertThat(vieja.queryForObject("SELECT count(*) FROM " + esquema + ".tipo_negocio", Integer.class)).isEqualTo(9);
            assertThat(vieja.queryForObject("SELECT count(*) FROM " + esquema + ".barrio", Integer.class)).isEqualTo(21);
            assertThat(vieja.queryForObject(
                    "SELECT nombre FROM " + esquema + ".negocio WHERE cuenta_id = 1", String.class))
                    .isEqualTo("Librería de prueba");
            assertThat(vieja.queryForObject(
                    "SELECT nombre FROM " + esquema + ".barrio WHERE orden = 4", String.class))
                    .isEqualTo("Santa Clara");
        } finally {
            vieja.execute("DROP SCHEMA IF EXISTS " + esquema + " CASCADE");
        }
    }

    @Test
    void cadaCarreraTieneAlMenosUnaHabilidadDelCatalogo() {
        Integer carrerasSinHabilidades = jdbcTemplate.queryForObject("""
                SELECT count(*)
                FROM carrera c
                WHERE NOT EXISTS (
                    SELECT 1 FROM carrera_habilidad ch WHERE ch.carrera_nombre = c.nombre
                )
                """, Integer.class);
        assertThat(carrerasSinHabilidades).isZero();

        Integer habilidadesHuerfanas = jdbcTemplate.queryForObject("""
                SELECT count(*)
                FROM carrera_habilidad ch
                LEFT JOIN habilidad h ON h.nombre = ch.habilidad_nombre
                WHERE h.nombre IS NULL
                """, Integer.class);
        assertThat(habilidadesHuerfanas).isZero();
    }

    private int contar(String tabla) {
        Integer total = jdbcTemplate.queryForObject("SELECT count(*) FROM " + tabla, Integer.class);
        return total == null ? 0 : total;
    }
}
