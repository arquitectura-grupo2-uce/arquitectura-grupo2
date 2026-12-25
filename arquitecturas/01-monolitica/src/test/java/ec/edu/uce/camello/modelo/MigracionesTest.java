package ec.edu.uce.camello.modelo;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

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

    @Test
    void todasLasMigracionesEstanAplicadasYSinPendientes() {
        assertThat(flyway.info().applied().length).isGreaterThanOrEqualTo(6);
        assertThat(flyway.info().pending()).isEmpty();

        List<Boolean> exitosas = jdbcTemplate.queryForList(
                "SELECT success FROM flyway_schema_history WHERE installed_rank IS NOT NULL", Boolean.class);
        assertThat(exitosas).hasSizeGreaterThanOrEqualTo(6).containsOnly(true);
    }

    @Test
    void creaLasTablasDelModelo() {
        List<String> tablas = jdbcTemplate.queryForList("""
                SELECT table_name
                FROM information_schema.tables
                WHERE table_schema = current_schema() AND table_type = 'BASE TABLE'
                """, String.class);

        assertThat(tablas).contains(
                "cuenta", "estudiante", "clase", "estudiante_habilidad", "eleccion", "negocio",
                "negocio_rasgo", "codigo_ingreso", "sesion", "oferta", "oferta_habilidad",
                "oferta_tarea", "postulacion", "trabajo", "calificacion", "calificacion_etiqueta",
                "oferta_guardada", "bloque_ocupado", "experiencia", "gusto", "categoria",
                "tipo_negocio", "barrio", "carrera", "habilidad", "carrera_habilidad");
    }

    @Test
    void cargaLosCatalogosFijosDelContrato() {
        assertThat(contar("carrera")).isEqualTo(3);
        assertThat(contar("categoria")).isEqualTo(9);
        assertThat(contar("gusto")).isEqualTo(5);
        assertThat(contar("barrio")).isEqualTo(3);
        assertThat(contar("tipo_negocio")).isEqualTo(3);

        Long apariciones = jdbcTemplate.queryForObject(
                "SELECT sum(apariciones_en_el_juego) FROM gusto", Long.class);
        assertThat(apariciones).isEqualTo(12L);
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
