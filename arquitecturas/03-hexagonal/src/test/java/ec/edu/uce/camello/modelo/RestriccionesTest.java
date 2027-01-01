package ec.edu.uce.camello.modelo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Date;
import java.util.List;

import org.bson.Document;
import org.bson.types.Decimal128;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import com.mongodb.MongoWriteException;
import com.mongodb.client.MongoDatabase;

import ec.edu.uce.pruebas.ApoyoDePruebas;

@SpringBootTest
@ActiveProfiles("test")
class RestriccionesTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    @Qualifier("jdbcPostulaciones")
    private JdbcTemplate jdbcPostulaciones;

    @Autowired
    @Qualifier("mongoOfertas")
    private MongoDatabase mongoOfertas;

    @Autowired
    @Qualifier("mongoEmparejamiento")
    private MongoDatabase mongoEmparejamiento;

    @Autowired
    private StringRedisTemplate redis;

    @BeforeEach
    void limpiar() {
        ApoyoDePruebas.limpiar(
                jdbcTemplate, jdbcPostulaciones, mongoOfertas, mongoEmparejamiento, redis);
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
        Document oferta = ofertaMongoValida(1L, negocioId)
                .append("habilidades", List.of("Inventario"));
        mongoOfertas.getCollection("oferta").insertOne(oferta);

        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM estudiante_habilidad WHERE estudiante_id = ?", Integer.class, estudianteId))
                .isEqualTo(1);
        assertThat(mongoOfertas.getCollection("oferta").countDocuments()).isEqualTo(1L);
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
    void validadorDeMongoRechazaOfertaDeUnDiaConDiaDeLaSemana() {
        Document invalida = ofertaMongoValida(1L, 10L)
                .append("turno", new Document("tipo", "UNICO")
                        .append("dia", "LUNES")
                        .append("desde", "09:00")
                        .append("hasta", "11:00"));

        assertThatThrownBy(() -> mongoOfertas.getCollection("oferta").insertOne(invalida))
                .isInstanceOf(MongoWriteException.class);
    }

    @Test
    void validadorDeMongoRechazaOfertaConPagoFueraDeRangoOTituloCortoOHoraInvertidaOCampoNulo() {
        Document pagoAlto = ofertaMongoValida(1L, 10L)
                .append("pagoPorDia", new Decimal128(new BigDecimal("501")));
        assertThatThrownBy(() -> mongoOfertas.getCollection("oferta").insertOne(pagoAlto))
                .isInstanceOf(MongoWriteException.class);

        Document tituloCorto = ofertaMongoValida(2L, 10L)
                .append("titulo", "   abc  ");
        assertThatThrownBy(() -> mongoOfertas.getCollection("oferta").insertOne(tituloCorto))
                .isInstanceOf(MongoWriteException.class);

        Document rangoInvertido = ofertaMongoValida(3L, 10L)
                .append("turno", new Document("tipo", "SEMANAL")
                        .append("dia", "LUNES")
                        .append("desde", "14:00")
                        .append("hasta", "10:00"));
        assertThatThrownBy(() -> mongoOfertas.getCollection("oferta").insertOne(rangoInvertido))
                .isInstanceOf(MongoWriteException.class);

        Document conFotoNull = ofertaMongoValida(4L, 10L)
                .append("fotoUrl", null);
        assertThatThrownBy(() -> mongoOfertas.getCollection("oferta").insertOne(conFotoNull))
                .isInstanceOf(MongoWriteException.class);
    }

    @Test
    void validadorDeMongoRechazaExperienciaInvalidaEnEmparejamiento() {
        Document categoriaMala = new Document("_id", 1L)
                .append("experiencia", new Document("INVENTADA", 1));
        assertThatThrownBy(() -> mongoEmparejamiento.getCollection("estudiante").insertOne(categoriaMala))
                .isInstanceOf(MongoWriteException.class);

        Document cantidadNegativa = new Document("_id", 2L)
                .append("experiencia", new Document("DATOS", -1));
        assertThatThrownBy(() -> mongoEmparejamiento.getCollection("estudiante").insertOne(cantidadNegativa))
                .isInstanceOf(MongoWriteException.class);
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

    private static Document ofertaMongoValida(long id, long negocioId) {
        return new Document("_id", id)
                .append("negocioId", negocioId)
                .append("titulo", "Soporte tecnico")
                .append("descripcion", "Atender el mostrador de la libreria.")
                .append("categoria", "SOPORTE_TECNICO")
                .append("turno", new Document("tipo", "SEMANAL")
                        .append("dia", "LUNES")
                        .append("desde", "09:00")
                        .append("hasta", "11:00"))
                .append("pagoPorDia", new Decimal128(new BigDecimal("15")))
                .append("formaDePago", "EFECTIVO")
                .append("estado", "PUBLICADA")
                .append("publicadaEn", Date.from(Instant.now()))
                .append("habilidades", List.of())
                .append("tareas", List.of());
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
