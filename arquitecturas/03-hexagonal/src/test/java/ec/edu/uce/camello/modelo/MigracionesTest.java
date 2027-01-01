package ec.edu.uce.camello.modelo;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import javax.sql.DataSource;

import org.bson.Document;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import com.mongodb.client.MongoDatabase;

import ec.edu.uce.camello.configuracion.ConfiguracionDeMongo;

@SpringBootTest
@ActiveProfiles("test")
class MigracionesTest {

    @Autowired
    private Flyway flywayCuentas;

    @Autowired
    @Qualifier("flywayPostulaciones")
    private Flyway flywayPostulaciones;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    @Qualifier("jdbcPostulaciones")
    private JdbcTemplate jdbcPostulaciones;

    @Autowired
    private DataSource cuentasDataSource;

    @Autowired
    @Qualifier("mongoOfertas")
    private MongoDatabase mongoOfertas;

    @Autowired
    @Qualifier("mongoEmparejamiento")
    private MongoDatabase mongoEmparejamiento;

    @Test
    void todasLasMigracionesEstanAplicadasYSinPendientes() {
        assertThat(flywayCuentas.info().applied().length).isGreaterThanOrEqualTo(4);
        assertThat(flywayCuentas.info().pending()).isEmpty();
        assertThat(flywayPostulaciones.info().applied().length).isGreaterThanOrEqualTo(2);
        assertThat(flywayPostulaciones.info().pending()).isEmpty();

        List<Boolean> exitosasCuentas = jdbcTemplate.queryForList(
                "SELECT success FROM flyway_schema_history WHERE installed_rank IS NOT NULL", Boolean.class);
        assertThat(exitosasCuentas).hasSizeGreaterThanOrEqualTo(4).containsOnly(true);

        List<Boolean> exitosasPostulaciones = jdbcPostulaciones.queryForList(
                "SELECT success FROM flyway_schema_history WHERE installed_rank IS NOT NULL", Boolean.class);
        assertThat(exitosasPostulaciones).hasSizeGreaterThanOrEqualTo(2).containsOnly(true);
    }

    @Test
    void creaLasTablasEnCadaBasePostgreSqlYDejaMongoListo() {
        List<String> tablasCuentas = jdbcTemplate.queryForList("""
                SELECT table_name
                FROM information_schema.tables
                WHERE table_schema = current_schema() AND table_type = 'BASE TABLE'
                """, String.class);

        assertThat(tablasCuentas).contains(
                "cuenta", "estudiante", "clase", "estudiante_habilidad", "eleccion", "negocio",
                "negocio_rasgo", "gusto", "categoria", "tipo_negocio", "barrio", "carrera",
                "habilidad", "carrera_habilidad");
        assertThat(tablasCuentas).doesNotContain(
                "codigo_ingreso", "sesion", "oferta", "oferta_habilidad", "oferta_tarea",
                "postulacion", "trabajo", "calificacion", "calificacion_etiqueta",
                "oferta_guardada", "bloque_ocupado", "experiencia");

        List<String> tablasPostulaciones = jdbcPostulaciones.queryForList("""
                SELECT table_name
                FROM information_schema.tables
                WHERE table_schema = current_schema() AND table_type = 'BASE TABLE'
                """, String.class);

        assertThat(tablasPostulaciones).contains(
                "postulacion", "trabajo", "calificacion", "calificacion_etiqueta",
                "horario_aceptado", "evento_saliente");

        List<String> coleccionesOfertas = new ArrayList<>();
        mongoOfertas.listCollectionNames().into(coleccionesOfertas);
        assertThat(coleccionesOfertas).contains("oferta", "contador");

        List<String> indicesOferta = new ArrayList<>();
        mongoOfertas.getCollection("oferta").listIndexes()
                .map(doc -> doc.getString("name"))
                .into(indicesOferta);
        assertThat(indicesOferta).contains("ix_oferta_negocio", "ix_oferta_estado_publicada");

        List<String> coleccionesEmparejamiento = new ArrayList<>();
        mongoEmparejamiento.listCollectionNames().into(coleccionesEmparejamiento);
        assertThat(coleccionesEmparejamiento).contains("estudiante");

        List<String> indicesEstudiante = new ArrayList<>();
        mongoEmparejamiento.getCollection("estudiante").listIndexes()
                .map(doc -> doc.getString("name"))
                .into(indicesEstudiante);
        assertThat(indicesEstudiante).contains("ix_estudiante_bloques_trabajo");
    }

    @Test
    void aplicarEstructuraDeMongoDosVecesNoFalla() {
        ConfiguracionDeMongo.aplicarEsquema(mongoOfertas, "db/mongo/ofertas.json");
        ConfiguracionDeMongo.aplicarEsquema(mongoEmparejamiento, "db/mongo/emparejamiento.json");

        Document info = mongoOfertas.runCommand(new Document("listCollections", 1)
                .append("filter", new Document("name", "oferta")));
        assertThat(info.get("cursor", Document.class)).isNotNull();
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
