package ec.edu.uce.pruebas;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class ApoyoDePruebasTest {

    @Test
    void fallaAntesDeLimpiarSiCualquieraDeLosCuatroAccesosNoUsaEsquemaDePruebas() {
        JdbcTemplate cuentas = conEsquema("hexagonal_pruebas_cuentas");
        JdbcTemplate ofertas = conEsquema("hexagonal_pruebas_ofertas");
        JdbcTemplate emparejamiento = conEsquema("hexagonal_pruebas_emparejamiento");
        JdbcTemplate postulaciones = conEsquema("hexagonal_pruebas_postulaciones");

        for (int posicion = 0; posicion < 4; posicion++) {
            JdbcTemplate malo = conEsquema("hexagonal_real");
            JdbcTemplate c = posicion == 0 ? malo : cuentas;
            JdbcTemplate o = posicion == 1 ? malo : ofertas;
            JdbcTemplate e = posicion == 2 ? malo : emparejamiento;
            JdbcTemplate p = posicion == 3 ? malo : postulaciones;

            assertThatThrownBy(() -> ApoyoDePruebas.limpiar(c, o, e, p))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("hexagonal_pruebas_");
            verify(c, never()).execute(anyString());
            verify(o, never()).execute(anyString());
            verify(e, never()).execute(anyString());
            verify(p, never()).execute(anyString());
        }
    }

    private static JdbcTemplate conEsquema(String esquema) {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject("SELECT current_schema()", String.class)).thenReturn(esquema);
        return jdbc;
    }
}
