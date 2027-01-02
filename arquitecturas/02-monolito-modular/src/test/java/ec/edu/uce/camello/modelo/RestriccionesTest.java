package ec.edu.uce.camello.modelo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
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
    void rechazaUnCorreoDuplicadoSinImportarMayusculas() {
        crearCuenta("EMPLEADOR", "repetida@uce.edu.ec");
        assertThatThrownBy(() -> crearCuenta("ESTUDIANTE", "Repetida@UCE.edu.ec"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_cuenta_correo");
    }

    @Test
    void permiteElMismoHashDeCodigoEnDosCuentas() {
        long primera = crearCuenta("ESTUDIANTE", "codigo1@uce.edu.ec");
        long segunda = crearCuenta("EMPLEADOR", "codigo2@ejemplo.ec");
        String hash = "hash-de-un-codigo-de-4-numeros";

        jdbcTemplate.update("""
                INSERT INTO cuentas.codigo_ingreso (cuenta_id, codigo_hash, vence_en)
                VALUES (?, ?, now() + interval '10 minutes')
                """, primera, hash);
        jdbcTemplate.update("""
                INSERT INTO cuentas.codigo_ingreso (cuenta_id, codigo_hash, vence_en)
                VALUES (?, ?, now() + interval '10 minutes')
                """, segunda, hash);

        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM cuentas.codigo_ingreso WHERE codigo_hash = ?", Integer.class, hash))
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
                INSERT INTO cuentas.estudiante (cuenta_id, carrera, semestre, fecha_nacimiento)
                VALUES (?, 'Carrera Inventada', 5, DATE '2003-05-10')
                """, cuentaId))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_estudiante_carrera");
    }

    @Test
    void rechazaUnSemestreFueraDeRango() {
        long cuentaId = crearCuenta("ESTUDIANTE", "semestre@uce.edu.ec");
        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO cuentas.estudiante (cuenta_id, carrera, semestre, fecha_nacimiento)
                VALUES (?, 'Pedagogía', 11, DATE '2003-05-10')
                """, cuentaId))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_estudiante_semestre");
    }

    @Test
    void rechazaUnaClaseQueTerminaAntesDeEmpezar() {
        long estudianteId = crearEstudiante("clase@uce.edu.ec");
        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO cuentas.clase (estudiante_id, dia, desde, hasta, materia)
                VALUES (?, 'LUNES', '11:00', '09:00', 'Programación Web')
                """, estudianteId))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_clase_rango");
    }

    @Test
    void rechazaUnaClaseConHoraQueNoEsEnPuntoNiMedia() {
        long estudianteId = crearEstudiante("hora@uce.edu.ec");
        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO cuentas.clase (estudiante_id, dia, desde, hasta, materia)
                VALUES (?, 'LUNES', '09:15', '10:00', 'Programación Web')
                """, estudianteId))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_clase_hora_desde");
    }

    @Test
    void rechazaUnaHabilidadDeEstudianteConMenosDeDosLetras() {
        long estudianteId = crearEstudiante("habilidad@uce.edu.ec");
        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO cuentas.estudiante_habilidad (estudiante_id, habilidad, orden)
                VALUES (?, 'X', 1)
                """, estudianteId))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_estudiante_habilidad_nombre");
    }

    @Test
    void permiteHabilidadesQueNoEstanEnElCatalogoDeCarreras() {
        long estudianteId = crearEstudiante("habilidad@uce.edu.ec");
        long negocioId = crearNegocio("habilidad@ejemplo.ec");
        long ofertaId = crearOferta(negocioId);

        jdbcTemplate.update("""
                INSERT INTO cuentas.estudiante_habilidad (estudiante_id, habilidad, orden)
                VALUES (?, 'Inventario', 1)
                """, estudianteId);
        jdbcTemplate.update("""
                INSERT INTO ofertas.oferta_habilidad (oferta_id, habilidad, orden)
                VALUES (?, 'Inventario', 1)
                """, ofertaId);
        jdbcTemplate.update("""
                INSERT INTO cuentas.negocio_rasgo (negocio_id, tipo, valor)
                VALUES (?, 'BUSCA_AYUDA', 'Inventario')
                """, negocioId);

        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM cuentas.estudiante_habilidad WHERE estudiante_id = ?", Integer.class, estudianteId))
                .isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM ofertas.oferta_habilidad WHERE oferta_id = ?", Integer.class, ofertaId))
                .isEqualTo(1);
    }

    @Test
    void rechazaUnNegocioConBarrioFueraDelCatalogo() {
        long cuentaId = crearCuenta("EMPLEADOR", "barrio@ejemplo.ec");
        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO cuentas.negocio (cuenta_id, nombre, tipo, barrio, direccion)
                VALUES (?, 'Negocio de Prueba', 'Minimarket', 'Barrio Inventado', 'Calle de Prueba 123')
                """, cuentaId))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_negocio_barrio");
    }

    @Test
    void rechazaUnEstiloDeNegocioFueraDelContrato() {
        long negocioId = crearNegocio("estilo@ejemplo.ec");
        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO cuentas.negocio_rasgo (negocio_id, tipo, valor)
                VALUES (?, 'ESTILO', 'ESTILO_INVENTADO')
                """, negocioId))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_negocio_rasgo_valor");
    }

    @Test
    void rechazaUnaOfertaDeUnDiaConDiaDeLaSemana() {
        long negocioId = crearNegocio("turno@ejemplo.ec");
        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO ofertas.oferta (
                    negocio_id, titulo, descripcion, categoria, tipo_turno, dia, fecha,
                    desde, hasta, pago_por_dia, forma_de_pago
                )
                VALUES (?, 'Soporte tecnico', 'Atender el mostrador de la libreria.',
                        'SOPORTE_TECNICO', 'UNICO', 'LUNES', NULL,
                        '09:00', '11:00', 15, 'EFECTIVO')
                """, negocioId))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_oferta_turno");
    }

    @Test
    void rechazaUnaOfertaConPagoFueraDeRango() {
        long negocioId = crearNegocio("pago@ejemplo.ec");
        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO ofertas.oferta (
                    negocio_id, titulo, descripcion, categoria, tipo_turno, dia,
                    desde, hasta, pago_por_dia, forma_de_pago
                )
                VALUES (?, 'Soporte tecnico', 'Atender el mostrador de la libreria.',
                        'SOPORTE_TECNICO', 'SEMANAL', 'LUNES',
                        '09:00', '11:00', 501, 'EFECTIVO')
                """, negocioId))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_oferta_pago");
    }

    @Test
    void rechazaDosPostulacionesDelMismoEstudianteALaMismaOferta() {
        long ofertaId = crearOferta(crearNegocio("postulacion@ejemplo.ec"));
        long estudianteId = crearEstudiante("postulacion@uce.edu.ec");

        crearPostulacion(ofertaId, estudianteId);

        assertThatThrownBy(() -> crearPostulacion(ofertaId, estudianteId))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_postulacion_oferta_estudiante");
    }

    @Test
    void rechazaUnaAfinidadQueNoSumaSuTotal() {
        long ofertaId = crearOferta(crearNegocio("afinidad@ejemplo.ec"));
        long estudianteId = crearEstudiante("afinidad@uce.edu.ec");

        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO postulaciones.postulacion (
                    oferta_id, estudiante_id, afinidad_total, afinidad_habilidades,
                    afinidad_experiencia, afinidad_cercania, afinidad_gustos
                )
                VALUES (?, ?, 80, 40, 12, 19, 10)
                """, ofertaId, estudianteId))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_postulacion_afinidad_suma");
    }

    @Test
    void rechazaDosPostulacionesAceptadasEnLaMismaOferta() {
        long negocioId = crearNegocio("aceptadas@ejemplo.ec");
        long ofertaId = crearOferta(negocioId);
        long primera = crearPostulacion(ofertaId, crearEstudiante("primera@uce.edu.ec"));
        long segunda = crearPostulacion(ofertaId, crearEstudiante("segunda@uce.edu.ec"));

        jdbcTemplate.update("UPDATE postulaciones.postulacion SET estado = 'ACEPTADA' WHERE id = ?", primera);

        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE postulaciones.postulacion SET estado = 'ACEPTADA' WHERE id = ?", segunda))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_postulacion_aceptada_por_oferta");
    }

    @Test
    void rechazaUnTrabajoTerminadoSinFechas() {
        long ofertaId = crearOferta(crearNegocio("trabajo@ejemplo.ec"));
        long postulacionId = crearPostulacion(ofertaId, crearEstudiante("trabajo@uce.edu.ec"));
        long trabajoId = crearTrabajo(postulacionId);

        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE postulaciones.trabajo SET estado = 'TERMINADO' WHERE id = ?", trabajoId))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_trabajo_fechas");
    }

    @Test
    void rechazaDosCalificacionesDelMismoAutorYPeriodo() {
        long ofertaId = crearOferta(crearNegocio("calificacion@ejemplo.ec"));
        long postulacionId = crearPostulacion(ofertaId, crearEstudiante("calificacion@uce.edu.ec"));
        long trabajoId = crearTrabajo(postulacionId);

        crearCalificacion(trabajoId, "ESTUDIANTE", "2027-01");

        assertThatThrownBy(() -> crearCalificacion(trabajoId, "ESTUDIANTE", "2027-01"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_calificacion_trabajo_autor_periodo");
    }

    @Test
    void rechazaUnPeriodoDeCalificacionInvalido() {
        long ofertaId = crearOferta(crearNegocio("periodo@ejemplo.ec"));
        long postulacionId = crearPostulacion(ofertaId, crearEstudiante("periodo@uce.edu.ec"));
        long trabajoId = crearTrabajo(postulacionId);

        assertThatThrownBy(() -> crearCalificacion(trabajoId, "ESTUDIANTE", "2027-13"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_calificacion_periodo");
    }

    @Test
    void permiteUnRecorridoValidoHastaLaCalificacion() {
        long negocioId = crearNegocio("valido@ejemplo.ec");
        long ofertaId = crearOferta(negocioId);
        long estudianteId = crearEstudiante("valido@uce.edu.ec");
        long postulacionId = crearPostulacion(ofertaId, estudianteId);
        jdbcTemplate.update("UPDATE postulaciones.postulacion SET estado = 'ACEPTADA' WHERE id = ?", postulacionId);
        long trabajoId = crearTrabajo(postulacionId);

        long calificacionId = crearCalificacion(trabajoId, "ESTUDIANTE", "2027-01");

        assertThat(calificacionId).isPositive();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT afinidad_total FROM postulaciones.postulacion WHERE id = ?", Integer.class, postulacionId))
                .isEqualTo(81);
    }

    private long crearCuenta(String rol, String correo) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO cuentas.cuenta (rol, nombre, correo, foto_url)
                VALUES (?, 'Persona de Prueba', ?, '/fotos/prueba.png')
                RETURNING id
                """, Long.class, rol, correo);
    }

    private long crearEstudiante(String correo) {
        long cuentaId = crearCuenta("ESTUDIANTE", correo);
        jdbcTemplate.update("INSERT INTO cuentas.estudiante (cuenta_id) VALUES (?)", cuentaId);
        return cuentaId;
    }

    private long crearNegocio(String correo) {
        long cuentaId = crearCuenta("EMPLEADOR", correo);
        jdbcTemplate.update("INSERT INTO cuentas.negocio (cuenta_id) VALUES (?)", cuentaId);
        return cuentaId;
    }

    private long crearOferta(long negocioId) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO ofertas.oferta (
                    negocio_id, titulo, descripcion, categoria, tipo_turno, dia,
                    desde, hasta, pago_por_dia, forma_de_pago
                )
                VALUES (?, 'Soporte tecnico', 'Atender el mostrador de la libreria.',
                        'SOPORTE_TECNICO', 'SEMANAL', 'LUNES',
                        '09:00', '11:00', 15, 'EFECTIVO')
                RETURNING id
                """, Long.class, negocioId);
    }

    private long crearPostulacion(long ofertaId, long estudianteId) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO postulaciones.postulacion (
                    oferta_id, estudiante_id, afinidad_total, afinidad_habilidades,
                    afinidad_experiencia, afinidad_cercania, afinidad_gustos
                )
                VALUES (?, ?, 81, 40, 12, 19, 10)
                RETURNING id
                """, Long.class, ofertaId, estudianteId);
    }

    private long crearTrabajo(long postulacionId) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO postulaciones.trabajo (postulacion_id)
                VALUES (?)
                RETURNING id
                """, Long.class, postulacionId);
    }

    private long crearCalificacion(long trabajoId, String autor, String periodo) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO postulaciones.calificacion (trabajo_id, autor, periodo, nota)
                VALUES (?, ?, ?, 5)
                RETURNING id
                """, Long.class, trabajoId, autor, periodo);
    }
}
