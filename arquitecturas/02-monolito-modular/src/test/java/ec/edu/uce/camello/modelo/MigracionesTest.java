package ec.edu.uce.camello.modelo;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class MigracionesTest {

    @Autowired
    private Flyway flyway;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private DataSource dataSource;

    @Test
    void todasLasMigracionesEstanAplicadasYSinPendientes() {
        assertThat(flyway.info().applied().length).isGreaterThanOrEqualTo(7);
        assertThat(flyway.info().pending()).isEmpty();

        List<Boolean> exitosas = jdbcTemplate.queryForList(
                "SELECT success FROM flyway_schema_history WHERE installed_rank IS NOT NULL", Boolean.class);
        assertThat(exitosas).hasSizeGreaterThanOrEqualTo(7).containsOnly(true);
    }

    @Test
    void creaLasTablasDelModelo() {
        List<String> tablas = jdbcTemplate.queryForList("""
                SELECT table_name
                FROM information_schema.tables
                WHERE table_schema IN (
                    current_schema(), 'cuentas', 'ofertas', 'postulaciones', 'emparejamiento'
                ) AND table_type = 'BASE TABLE'
                """, String.class);

        assertThat(tablas).contains(
                "cuenta", "estudiante", "clase", "estudiante_habilidad", "eleccion", "negocio",
                "negocio_rasgo", "codigo_ingreso", "sesion", "oferta", "oferta_habilidad",
                "oferta_tarea", "postulacion", "trabajo", "calificacion", "calificacion_etiqueta",
                "oferta_guardada", "bloque_ocupado", "experiencia", "gusto", "categoria",
                "tipo_negocio", "barrio", "carrera", "habilidad", "carrera_habilidad");

        List<String> tablasPostulaciones = jdbcTemplate.queryForList("""
                SELECT table_name
                FROM information_schema.tables
                WHERE table_schema = 'postulaciones' AND table_type = 'BASE TABLE'
                """, String.class);
        assertThat(tablasPostulaciones).containsExactlyInAnyOrder(
                "postulacion", "trabajo", "calificacion", "calificacion_etiqueta");

        List<String> tablasEmparejamiento = jdbcTemplate.queryForList("""
                SELECT table_name
                FROM information_schema.tables
                WHERE table_schema = 'emparejamiento' AND table_type = 'BASE TABLE'
                """, String.class);
        assertThat(tablasEmparejamiento).containsExactlyInAnyOrder(
                "oferta_guardada", "bloque_ocupado", "experiencia");
    }

    @Test
    void cuentasYOfertasTienenSusTablasEnSuPropioEsquema() {
        assertThat(tablasDe("cuentas")).containsExactlyInAnyOrder(
                "cuenta", "estudiante", "estudiante_habilidad", "clase", "eleccion",
                "negocio", "negocio_rasgo", "codigo_ingreso", "sesion");
        assertThat(tablasDe("ofertas")).containsExactlyInAnyOrder(
                "oferta", "oferta_habilidad", "oferta_tarea");
        assertThat(tablasDe("modular")).containsExactlyInAnyOrder(
                "gusto", "categoria", "tipo_negocio", "barrio", "carrera", "habilidad",
                "carrera_habilidad", "flyway_schema_history");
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
        String esquema = "migracion_v7_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        JdbcTemplate vieja = new JdbcTemplate(dataSource);
        try {
            Flyway.configure()
                    .dataSource(dataSource)
                    .schemas(esquema)
                    .defaultSchema(esquema)
                    .createSchemas(true)
                    .target("6")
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
                    .dataSource(dataSource)
                    .schemas(esquema)
                    .defaultSchema(esquema)
                    .target("7")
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

    private List<String> tablasDe(String esquema) {
        return jdbcTemplate.queryForList("""
                SELECT table_name
                FROM information_schema.tables
                WHERE table_schema = ? AND table_type = 'BASE TABLE'
                """, String.class, esquema);
    }

    private int contar(String tabla) {
        Integer total = jdbcTemplate.queryForObject("SELECT count(*) FROM " + tabla, Integer.class);
        return total == null ? 0 : total;
    }
}
