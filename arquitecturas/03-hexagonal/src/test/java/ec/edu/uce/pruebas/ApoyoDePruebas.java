package ec.edu.uce.pruebas;

import org.springframework.jdbc.core.JdbcTemplate;

/** Limpieza compartida de los cuatro esquemas de prueba en PostgreSQL. */
public final class ApoyoDePruebas {

    private static final String PREFIJO_ESPERADO = "hexagonal_pruebas_";

    private ApoyoDePruebas() {
    }

    public static void limpiar(
            JdbcTemplate jdbcCuentas,
            JdbcTemplate jdbcOfertas,
            JdbcTemplate jdbcEmparejamiento,
            JdbcTemplate jdbcPostulaciones) {
        exigirEsquemaDePruebas(jdbcCuentas);
        exigirEsquemaDePruebas(jdbcOfertas);
        exigirEsquemaDePruebas(jdbcEmparejamiento);
        exigirEsquemaDePruebas(jdbcPostulaciones);

        jdbcPostulaciones.execute("""
                TRUNCATE TABLE calificacion_etiqueta, calificacion, horario_aceptado,
                               trabajo, postulacion, evento_saliente
                RESTART IDENTITY CASCADE
                """);
        jdbcEmparejamiento.execute("""
                TRUNCATE TABLE oferta_guardada, bloque_ocupado, experiencia, trabajo_contado
                RESTART IDENTITY CASCADE
                """);
        jdbcOfertas.execute("""
                TRUNCATE TABLE oferta_tarea, oferta_habilidad, oferta
                RESTART IDENTITY CASCADE
                """);
        jdbcCuentas.execute("""
                TRUNCATE TABLE codigo_ingreso, sesion, cuenta
                RESTART IDENTITY CASCADE
                """);
    }

    static void exigirEsquemaDePruebas(JdbcTemplate jdbc) {
        String esquema = jdbc.queryForObject("SELECT current_schema()", String.class);
        if (esquema == null || !esquema.startsWith(PREFIJO_ESPERADO)) {
            throw new IllegalStateException(
                    "Solo se permite limpiar esquemas " + PREFIJO_ESPERADO + "*, no: " + esquema);
        }
    }
}
