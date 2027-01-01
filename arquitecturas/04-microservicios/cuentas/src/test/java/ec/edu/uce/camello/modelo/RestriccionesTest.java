package ec.edu.uce.camello.modelo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.PreparedStatement;
import java.sql.Time;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementCreator;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import ec.edu.uce.camello.CuentasAplicacion;

@ActiveProfiles("test")
@SpringBootTest(classes = CuentasAplicacion.class)
@Transactional
class RestriccionesTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void rechazaUnaCuentaConRolDesconocido() {
        assertThatThrownBy(() -> crearCuenta("ADMIN", "admin@ejemplo.ec"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_cuenta_rol");
    }

    @Test
    void rechazaUnCorreoConMayusculasYUnCorreoDuplicado() {
        crearCuenta("EMPLEADOR", "repetida@uce.edu.ec");
        assertThatThrownBy(() -> crearCuenta("ESTUDIANTE", "Repetida@UCE.edu.ec"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_cuenta_correo_minusculas");
        assertThatThrownBy(() -> crearCuenta("ESTUDIANTE", "repetida@uce.edu.ec"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_cuenta_correo");
    }

    @Test
    void permiteElMismoHashDeCodigoEnDosCuentas() {
        long primera = crearCuenta("ESTUDIANTE", "codigo1@uce.edu.ec");
        long segunda = crearCuenta("EMPLEADOR", "codigo2@ejemplo.ec");
        String hash = "hash-de-un-codigo-de-4-numeros";
        OffsetDateTime venceEn = OffsetDateTime.ofInstant(Instant.now().plusSeconds(600), ZoneOffset.UTC);

        jdbcTemplate.update("""
                INSERT INTO codigo_ingreso (cuenta_id, codigo_hash, vence_en)
                VALUES (?, ?, ?)
                """, primera, hash, venceEn);
        jdbcTemplate.update("""
                INSERT INTO codigo_ingreso (cuenta_id, codigo_hash, vence_en)
                VALUES (?, ?, ?)
                """, segunda, hash, venceEn);

        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM codigo_ingreso WHERE codigo_hash = ?", Integer.class, hash))
                .isEqualTo(2);
    }

    @Test
    void rechazaUnEstudianteConCorreoQueNoEsDeLaUce() {
        assertThatThrownBy(() -> crearCuenta("ESTUDIANTE", "estudiante@gmail.com"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_cuenta_correo_estudiante");
    }

    @Test
    void rechazaUnBarrioConCoordenadasFueraDeRango() {
        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO barrio (nombre, latitud, longitud, km_desde_uce, orden)
                VALUES ('Barrio de Prueba', 91, -78.5, 1, 99)
                """))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_barrio_latitud");
    }

    @Test
    void rechazaUnEstudianteConCarreraFueraDelCatalogo() {
        long cuentaId = crearCuenta("ESTUDIANTE", "carrera@uce.edu.ec");
        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO estudiante (cuenta_id, carrera, semestre, fecha_nacimiento)
                VALUES (?, 'Carrera Inventada', 5, DATE '2003-05-10')
                """, cuentaId))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_estudiante_carrera");
    }

    @Test
    void rechazaUnSemestreFueraDeRango() {
        long cuentaId = crearCuenta("ESTUDIANTE", "semestre@uce.edu.ec");
        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO estudiante (cuenta_id, carrera, semestre, fecha_nacimiento)
                VALUES (?, 'Pedagogía', 11, DATE '2003-05-10')
                """, cuentaId))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_estudiante_semestre");
    }

    @Test
    void rechazaUnaClaseQueTerminaAntesDeEmpezar() {
        long estudianteId = crearEstudiante("clase@uce.edu.ec");
        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO clase (estudiante_id, dia, desde, hasta, materia)
                VALUES (?, 'LUNES', ?, ?, 'Programación Web')
                """, estudianteId, Time.valueOf("11:00:00"), Time.valueOf("09:00:00")))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_clase_rango");
    }

    @Test
    void rechazaUnaClaseConHoraQueNoEsEnPuntoNiMedia() {
        long estudianteId = crearEstudiante("hora@uce.edu.ec");
        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO clase (estudiante_id, dia, desde, hasta, materia)
                VALUES (?, 'LUNES', ?, ?, 'Programación Web')
                """, estudianteId, Time.valueOf("09:15:00"), Time.valueOf("10:00:00")))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_clase_hora_desde");
    }

    @Test
    void rechazaUnaHabilidadDeEstudianteConMenosDeDosLetras() {
        long estudianteId = crearEstudiante("habilidad@uce.edu.ec");
        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO estudiante_habilidad (estudiante_id, habilidad, orden)
                VALUES (?, 'X', 1)
                """, estudianteId))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_estudiante_habilidad_nombre");
    }

    @Test
    void permiteHabilidadesQueNoEstanEnElCatalogoDeCarreras() {
        long estudianteId = crearEstudiante("habilidad@uce.edu.ec");
        long negocioId = crearNegocio("habilidad@ejemplo.ec");

        jdbcTemplate.update("""
                INSERT INTO estudiante_habilidad (estudiante_id, habilidad, orden)
                VALUES (?, 'Inventario', 1)
                """, estudianteId);
        jdbcTemplate.update("""
                INSERT INTO negocio_rasgo (negocio_id, tipo, valor)
                VALUES (?, 'BUSCA_AYUDA', 'Inventario')
                """, negocioId);

        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM estudiante_habilidad WHERE estudiante_id = ?", Integer.class, estudianteId))
                .isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM negocio_rasgo WHERE negocio_id = ?", Integer.class, negocioId))
                .isEqualTo(1);
    }

    @Test
    void rechazaUnNegocioConBarrioFueraDelCatalogo() {
        long cuentaId = crearCuenta("EMPLEADOR", "barrio@ejemplo.ec");
        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO negocio (cuenta_id, nombre, tipo, barrio, direccion)
                VALUES (?, 'Negocio de Prueba', 'Minimarket', 'Barrio Inventado', 'Calle de Prueba 123')
                """, cuentaId))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_negocio_barrio");
    }

    @Test
    void rechazaUnEstiloDeNegocioFueraDelContrato() {
        long negocioId = crearNegocio("estilo@ejemplo.ec");
        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO negocio_rasgo (negocio_id, tipo, valor)
                VALUES (?, 'ESTILO', 'ESTILO_INVENTADO')
                """, negocioId))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_negocio_rasgo_valor");
    }

    private long crearCuenta(String rol, String correo) {
        KeyHolder holder = new GeneratedKeyHolder();
        jdbcTemplate.update((PreparedStatementCreator) con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO cuenta (rol, nombre, correo, foto_url)
                    VALUES (?, 'Persona de Prueba', ?, '/fotos/prueba.png')
                    """, new String[] {"id"});
            ps.setString(1, rol);
            ps.setString(2, correo);
            return ps;
        }, holder);
        return (Long) holder.getKeys().get("id");
    }

    private long crearEstudiante(String correo) {
        long cuentaId = crearCuenta("ESTUDIANTE", correo);
        jdbcTemplate.update("INSERT INTO estudiante (cuenta_id) VALUES (?)", cuentaId);
        return cuentaId;
    }

    private long crearNegocio(String correo) {
        long cuentaId = crearCuenta("EMPLEADOR", correo);
        jdbcTemplate.update("INSERT INTO negocio (cuenta_id) VALUES (?)", cuentaId);
        return cuentaId;
    }
}
