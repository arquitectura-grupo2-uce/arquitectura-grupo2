package ec.edu.uce.camello.emparejamiento;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class GuardadosRepositorioTest {

    @Autowired
    private GuardadosRepositorio repositorio;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private long dani;
    private long oferta;

    @BeforeEach
    void prepararDatos() {
        dani = crearCuenta("ESTUDIANTE", "dani.prueba@uce.edu.ec");
        jdbcTemplate.update("INSERT INTO cuentas.estudiante (cuenta_id) VALUES (?)", dani);
        long negocio = crearCuenta("EMPLEADOR", "libreria.prueba@ejemplo.ec");
        jdbcTemplate.update("INSERT INTO cuentas.negocio (cuenta_id) VALUES (?)", negocio);
        oferta = crearOferta(negocio);
    }

    @Test
    void guardarDosVecesDejaUnaSola() {
        repositorio.guardar(dani, oferta);
        repositorio.guardar(dani, oferta);

        assertThat(repositorio.guardadasPor(dani)).containsExactly(oferta);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM emparejamiento.oferta_guardada WHERE estudiante_id = ?", Integer.class, dani))
                .isEqualTo(1);
    }

    @Test
    void quitarDosVecesNoFalla() {
        repositorio.guardar(dani, oferta);

        repositorio.quitar(dani, oferta);
        repositorio.quitar(dani, oferta);

        assertThat(repositorio.guardadasPor(dani)).isEmpty();
    }

    private long crearCuenta(String rol, String correo) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO cuentas.cuenta (rol, nombre, correo, foto_url)
                VALUES (?, 'Persona de Prueba', ?, '/fotos/prueba.png')
                RETURNING id
                """, Long.class, rol, correo);
    }

    private long crearOferta(long negocioId) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO ofertas.oferta (
                    negocio_id, titulo, descripcion, categoria, tipo_turno, dia,
                    desde, hasta, pago_por_dia, forma_de_pago
                )
                VALUES (?, 'Soporte técnico', 'Revisar las computadoras de la librería.',
                        'SOPORTE_TECNICO', 'SEMANAL', 'LUNES',
                        '09:00', '11:00', 15, 'EFECTIVO')
                RETURNING id
                """, Long.class, negocioId);
    }
}
