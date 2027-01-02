package ec.edu.uce.camello.modelo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import ec.edu.uce.pruebas.ApoyoDePruebas;

@SpringBootTest
@ActiveProfiles("test")
class RestriccionesTest {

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

    @BeforeEach
    void limpiar() {
        ApoyoDePruebas.limpiar(
                jdbcTemplate, jdbcOfertas, jdbcEmparejamiento, jdbcPostulaciones);
    }

    @Test
    void rechazaUnaCuentaConRolDesconocido() {
        assertThatThrownBy(() -> crearCuenta("ADMIN", "admin@ejemplo.ec"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_cuenta_rol");
    }

    @Test
    void rechazaUnCorreoDuplicadoSinImportarMayusculas() {
        crearCuenta("EMPLEADOR", "repetida@uce.edu.ec");
        assertThatThrownBy(() -> crearCuenta("ESTUDIANTE", "Repetida@UCE.edu.ec"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_cuenta_correo");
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
                VALUES (?, 'LUNES', '11:00', '09:00', 'Programación Web')
                """, estudianteId))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_clase_rango");
    }

    @Test
    void rechazaUnaClaseConHoraQueNoEsEnPuntoNiMedia() {
        long estudianteId = crearEstudiante("hora@uce.edu.ec");
        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO clase (estudiante_id, dia, desde, hasta, materia)
                VALUES (?, 'LUNES', '09:15', '10:00', 'Programación Web')
                """, estudianteId))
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
        long ofertaId = jdbcOfertas.queryForObject("""
                INSERT INTO oferta (
                    negocio_id, titulo, descripcion, categoria, tipo_turno, dia, fecha,
                    desde, hasta, pago_por_dia, forma_de_pago
                )
                VALUES (?, 'Soporte tecnico', 'Atender el mostrador de la libreria.',
                        'SOPORTE_TECNICO', 'SEMANAL', 'LUNES', NULL, '09:00', '11:00', 15, 'EFECTIVO')
                RETURNING id
                """, Long.class, negocioId);
        jdbcOfertas.update("""
                INSERT INTO oferta_habilidad (oferta_id, habilidad, orden)
                VALUES (?, 'Inventario', 1)
                """, ofertaId);

        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM estudiante_habilidad WHERE estudiante_id = ?", Integer.class, estudianteId))
                .isEqualTo(1);
        assertThat(jdbcOfertas.queryForObject(
                "SELECT count(*) FROM oferta_habilidad WHERE oferta_id = ?", Integer.class, ofertaId))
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

    @Test
    void rechazaOfertaDeUnDiaConDiaDeLaSemanaORangoInvertidoOPagoFueraDeRangoOTituloCorto() {
        assertThatThrownBy(() -> jdbcOfertas.update("""
                INSERT INTO oferta (
                    negocio_id, titulo, descripcion, categoria, tipo_turno, dia, fecha,
                    desde, hasta, pago_por_dia, forma_de_pago
                )
                VALUES (10, 'Soporte tecnico', 'Atender el mostrador de la libreria.',
                        'SOPORTE_TECNICO', 'UNICO', 'LUNES', NULL, '09:00', '11:00', 15, 'EFECTIVO')
                """))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_oferta_turno");

        assertThatThrownBy(() -> jdbcOfertas.update("""
                INSERT INTO oferta (
                    negocio_id, titulo, descripcion, categoria, tipo_turno, dia, fecha,
                    desde, hasta, pago_por_dia, forma_de_pago
                )
                VALUES (10, 'Soporte tecnico', 'Atender el mostrador de la libreria.',
                        'SOPORTE_TECNICO', 'SEMANAL', 'LUNES', NULL, '09:00', '11:00', 501, 'EFECTIVO')
                """))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_oferta_pago");

        assertThatThrownBy(() -> jdbcOfertas.update("""
                INSERT INTO oferta (
                    negocio_id, titulo, descripcion, categoria, tipo_turno, dia, fecha,
                    desde, hasta, pago_por_dia, forma_de_pago
                )
                VALUES (10, '   abc  ', 'Atender el mostrador de la libreria.',
                        'SOPORTE_TECNICO', 'SEMANAL', 'LUNES', NULL, '09:00', '11:00', 15, 'EFECTIVO')
                """))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_oferta_titulo");

        assertThatThrownBy(() -> jdbcOfertas.update("""
                INSERT INTO oferta (
                    negocio_id, titulo, descripcion, categoria, tipo_turno, dia, fecha,
                    desde, hasta, pago_por_dia, forma_de_pago
                )
                VALUES (10, 'Soporte tecnico', 'Atender el mostrador de la libreria.',
                        'SOPORTE_TECNICO', 'SEMANAL', 'LUNES', NULL, '14:00', '10:00', 15, 'EFECTIVO')
                """))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_oferta_rango");
    }

    @Test
    void rechazaExperienciaNegativaOBloqueInvalidoEnEmparejamiento() {
        assertThatThrownBy(() -> jdbcEmparejamiento.update("""
                INSERT INTO experiencia (estudiante_id, categoria, cantidad)
                VALUES (2, 'DATOS', -1)
                """))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_experiencia_cantidad");

        assertThatThrownBy(() -> jdbcEmparejamiento.update("""
                INSERT INTO bloque_ocupado (
                    estudiante_id, trabajo_id, titulo, tipo_turno, dia, fecha, desde, hasta
                )
                VALUES (2, 1, 'Turno malo', 'UNICO', 'LUNES', NULL, '09:00', '11:00')
                """))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_bloque_ocupado_turno");
    }

    @Test
    void rechazaDosPostulacionesDelMismoEstudianteALaMismaOferta() {
        crearPostulacion(100L, 10L);

        assertThatThrownBy(() -> crearPostulacion(100L, 10L))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_postulacion_oferta_estudiante");
    }

    @Test
    void rechazaUnaAfinidadQueNoSumaSuTotal() {
        assertThatThrownBy(() -> jdbcPostulaciones.update("""
                INSERT INTO postulacion (
                    oferta_id, estudiante_id, afinidad_total, afinidad_habilidades,
                    afinidad_experiencia, afinidad_cercania, afinidad_gustos
                )
                VALUES (100, 10, 80, 40, 12, 19, 10)
                """))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_postulacion_afinidad_suma");
    }

    @Test
    void rechazaDosPostulacionesAceptadasEnLaMismaOferta() {
        long primera = crearPostulacion(100L, 10L);
        long segunda = crearPostulacion(100L, 11L);

        jdbcPostulaciones.update("UPDATE postulacion SET estado = 'ACEPTADA' WHERE id = ?", primera);

        assertThatThrownBy(() -> jdbcPostulaciones.update(
                "UPDATE postulacion SET estado = 'ACEPTADA' WHERE id = ?", segunda))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_postulacion_aceptada_por_oferta");
    }

    @Test
    void rechazaUnTrabajoTerminadoSinFechas() {
        long postulacionId = crearPostulacion(100L, 10L);
        long trabajoId = crearTrabajo(postulacionId);

        assertThatThrownBy(() -> jdbcPostulaciones.update(
                "UPDATE trabajo SET estado = 'TERMINADO' WHERE id = ?", trabajoId))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_trabajo_fechas");
    }

    @Test
    void rechazaDosCalificacionesDelMismoAutorYPeriodo() {
        long postulacionId = crearPostulacion(100L, 10L);
        long trabajoId = crearTrabajo(postulacionId);

        crearCalificacion(trabajoId, "ESTUDIANTE", "2027-01");

        assertThatThrownBy(() -> crearCalificacion(trabajoId, "ESTUDIANTE", "2027-01"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_calificacion_trabajo_autor_periodo");
    }

    @Test
    void rechazaUnPeriodoDeCalificacionInvalido() {
        long postulacionId = crearPostulacion(100L, 10L);
        long trabajoId = crearTrabajo(postulacionId);

        assertThatThrownBy(() -> crearCalificacion(trabajoId, "ESTUDIANTE", "2027-13"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_calificacion_periodo");
    }

    @Test
    void permiteUnRecorridoValidoHastaLaCalificacion() {
        long postulacionId = crearPostulacion(100L, 10L);
        jdbcPostulaciones.update("UPDATE postulacion SET estado = 'ACEPTADA' WHERE id = ?", postulacionId);
        long trabajoId = crearTrabajo(postulacionId);

        long calificacionId = crearCalificacion(trabajoId, "ESTUDIANTE", "2027-01");

        assertThat(calificacionId).isPositive();
        assertThat(jdbcPostulaciones.queryForObject(
                "SELECT afinidad_total FROM postulacion WHERE id = ?", Integer.class, postulacionId))
                .isEqualTo(81);
    }

    private long crearCuenta(String rol, String correo) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO cuenta (rol, nombre, correo, foto_url)
                VALUES (?, 'Persona de Prueba', ?, '/fotos/prueba.png')
                RETURNING id
                """, Long.class, rol, correo);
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

    private long crearPostulacion(long ofertaId, long estudianteId) {
        return jdbcPostulaciones.queryForObject("""
                INSERT INTO postulacion (
                    oferta_id, estudiante_id, afinidad_total, afinidad_habilidades,
                    afinidad_experiencia, afinidad_cercania, afinidad_gustos
                )
                VALUES (?, ?, 81, 40, 12, 19, 10)
                RETURNING id
                """, Long.class, ofertaId, estudianteId);
    }

    private long crearTrabajo(long postulacionId) {
        return jdbcPostulaciones.queryForObject("""
                INSERT INTO trabajo (postulacion_id)
                VALUES (?)
                RETURNING id
                """, Long.class, postulacionId);
    }

    private long crearCalificacion(long trabajoId, String autor, String periodo) {
        return jdbcPostulaciones.queryForObject("""
                INSERT INTO calificacion (trabajo_id, autor, periodo, nota)
                VALUES (?, ?, ?, 5)
                RETURNING id
                """, Long.class, trabajoId, autor, periodo);
    }
}
