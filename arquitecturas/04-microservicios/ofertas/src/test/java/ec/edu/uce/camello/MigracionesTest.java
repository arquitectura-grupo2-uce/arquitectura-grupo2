package ec.edu.uce.camello;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class MigracionesTest extends PruebaOfertasBase {

    @Autowired
    private Flyway flyway;

    @Test
    void aplicaTodasLasMigracionesYCreaSoloTablasDeOfertas() {
        assertThat(flyway.info().applied().length).isGreaterThanOrEqualTo(2);
        assertThat(flyway.info().pending()).isEmpty();

        List<String> tablas = jdbcTemplate.queryForList("""
                SELECT lower(table_name)
                FROM information_schema.tables
                WHERE lower(table_schema) = lower(current_schema()) AND table_type = 'BASE TABLE'
                """, String.class);

        assertThat(tablas).contains(
                "categoria", "oferta", "oferta_habilidad", "oferta_tarea",
                "evento_saliente", "evento_procesado");
        assertThat(tablas).doesNotContain(
                "cuenta", "negocio", "estudiante", "postulacion", "trabajo", "bloque_ocupado");
    }

    @Test
    void cargaLasNueveCategoriasDelContrato() {
        Integer total = jdbcTemplate.queryForObject("SELECT count(*) FROM categoria", Integer.class);
        assertThat(total).isEqualTo(9);
    }
}
