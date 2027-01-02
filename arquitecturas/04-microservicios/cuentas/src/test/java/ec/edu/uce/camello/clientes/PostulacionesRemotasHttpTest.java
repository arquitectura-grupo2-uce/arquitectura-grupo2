package ec.edu.uce.camello.clientes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import ec.edu.uce.camello.CuentasAplicacion;
import ec.edu.uce.camello.cuentas.Nota;
import ec.edu.uce.camello.cuentas.NotaDelNegocio;
import ec.edu.uce.camello.pruebas.StubHttp;

/**
 * Si Postulaciones no responde, Cuentas muestra la última nota y cantidad conocidas
 * (o nota vacía y 0) y nunca devuelve 503 por esto.
 */
@ActiveProfiles("test")
@SpringBootTest(classes = CuentasAplicacion.class)
class PostulacionesRemotasHttpTest {

    @Autowired
    private PostulacionesRemotasHttp postulaciones;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static StubHttp POSTULACIONES;

    private static StubHttp crearStub() {
        try {
            return new StubHttp();
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    @DynamicPropertySource
    static void apuntarUrl(DynamicPropertyRegistry registro) {
        POSTULACIONES = crearStub();
        registro.add("camello.servicios.postulaciones.url", () -> POSTULACIONES.url());
    }

    @AfterAll
    static void cerrarStub() {
        POSTULACIONES.close();
    }

    @BeforeEach
    void limpiarCache() {
        jdbcTemplate.update("DELETE FROM nota_conocida");
        POSTULACIONES.limpiar();
    }

    @Test
    void devuelveLaNotaDePostulacionesYLaGuardaEnSuTabla() {
        POSTULACIONES.responder("/v1/interno/notas/estudiantes/7",
                "{\"promedio\":4.5,\"cantidad\":2}");

        Nota nota = postulaciones.notaDelEstudiante(7);

        assertThat(nota.promedio()).isEqualTo(new BigDecimal("4.5"));
        assertThat(nota.cantidad()).isEqualTo(2);

        BigDecimal guardada = jdbcTemplate.queryForObject(
                "SELECT promedio FROM nota_conocida WHERE tipo = 'ESTUDIANTE' AND id = 7",
                BigDecimal.class);
        assertThat(guardada).isEqualTo(new BigDecimal("4.5"));
        Integer cantidad = jdbcTemplate.queryForObject(
                "SELECT cantidad FROM nota_conocida WHERE tipo = 'ESTUDIANTE' AND id = 7",
                Integer.class);
        assertThat(cantidad).isEqualTo(2);
    }

    @Test
    void guardaLaNotaVaciaCuandoAunNoHayCalificaciones() {
        POSTULACIONES.responder("/v1/interno/notas/estudiantes/7",
                "{\"promedio\":null,\"cantidad\":0}");

        Nota nota = postulaciones.notaDelEstudiante(7);

        assertThat(nota.promedio()).isNull();
        assertThat(nota.cantidad()).isZero();
        Integer filas = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM nota_conocida WHERE tipo = 'ESTUDIANTE' AND id = 7 AND promedio IS NULL AND cantidad = 0",
                Integer.class);
        assertThat(filas).isEqualTo(1);
    }

    @Test
    void actualizaLaNotaConocidaEnCadaRespuestaCorrecta() {
        POSTULACIONES.responder("/v1/interno/notas/negocios/9",
                "{\"promedio\":4.0,\"cantidad\":1}");

        NotaDelNegocio primera = postulaciones.notaDelNegocio(9);
        assertThat(primera.promedio()).isEqualTo(new BigDecimal("4.0"));

        POSTULACIONES.responder("/v1/interno/notas/negocios/9",
                "{\"promedio\":4.7,\"cantidad\":3}");

        NotaDelNegocio segunda = postulaciones.notaDelNegocio(9);
        assertThat(segunda.promedio()).isEqualTo(new BigDecimal("4.7"));
        assertThat(segunda.cantidad()).isEqualTo(3);

        BigDecimal guardada = jdbcTemplate.queryForObject(
                "SELECT promedio FROM nota_conocida WHERE tipo = 'NEGOCIO' AND id = 9",
                BigDecimal.class);
        assertThat(guardada).isEqualTo(new BigDecimal("4.7"));
    }

    @Test
    void siPostulacionesNoRespondeUsaLaUltimaNotaYTrabajadoresConocidos() {
        jdbcTemplate.update("""
                INSERT INTO nota_conocida (tipo, id, promedio, cantidad)
                VALUES ('ESTUDIANTE', 7, 3.0, 1)
                """);
        jdbcTemplate.update("""
                INSERT INTO nota_conocida (tipo, id, promedio, cantidad, estudiantes_que_trabajaron)
                VALUES ('NEGOCIO', 9, 4.2, 5, 3)
                """);
        POSTULACIONES.simularCaida("/v1/interno/notas/estudiantes/7");
        POSTULACIONES.simularCaida("/v1/interno/notas/negocios/9");
        POSTULACIONES.simularCaida("/v1/interno/negocios/9/estudiantes-que-trabajaron");

        Nota nota = postulaciones.notaDelEstudiante(7);
        NotaDelNegocio notaNegocio = postulaciones.notaDelNegocio(9);
        int trabajadores = postulaciones.estudiantesQueTrabajaron(9);

        assertThat(nota.promedio()).isEqualTo(new BigDecimal("3.0"));
        assertThat(nota.cantidad()).isEqualTo(1);
        assertThat(notaNegocio.promedio()).isEqualTo(new BigDecimal("4.2"));
        assertThat(notaNegocio.cantidad()).isEqualTo(5);
        assertThat(trabajadores).isEqualTo(3);
    }

    @Test
    void siPostulacionesNoRespondeYSinNadaConocidoDevuelveVacioYCero() {
        POSTULACIONES.simularCaida("/v1/interno/notas/estudiantes/7");
        POSTULACIONES.simularCaida("/v1/interno/notas/negocios/9");
        POSTULACIONES.simularCaida("/v1/interno/negocios/9/estudiantes-que-trabajaron");

        assertThat(postulaciones.notaDelEstudiante(7).promedio()).isNull();
        assertThat(postulaciones.notaDelEstudiante(7).cantidad()).isZero();
        assertThat(postulaciones.notaDelNegocio(9).promedio()).isNull();
        assertThat(postulaciones.notaDelNegocio(9).cantidad()).isZero();
        assertThat(postulaciones.estudiantesQueTrabajaron(9)).isZero();

        // Nunca devuelve 503 por caídas de Postulaciones.
        assertDoesNotThrow(() -> postulaciones.notaDelEstudiante(7));
    }

    @Test
    void estudiantesQueTrabajaronGuardaElTotalYLoConservaSiLuegoCaePostulaciones() {
        POSTULACIONES.responder("/v1/interno/notas/negocios/9",
                "{\"promedio\":4.5,\"cantidad\":2}");
        POSTULACIONES.responder("/v1/interno/negocios/9/estudiantes-que-trabajaron",
                "{\"cantidad\":4}");

        assertThat(postulaciones.notaDelNegocio(9).promedio()).isEqualTo(new BigDecimal("4.5"));
        assertThat(postulaciones.estudiantesQueTrabajaron(9)).isEqualTo(4);

        POSTULACIONES.simularCaida("/v1/interno/notas/negocios/9");
        POSTULACIONES.simularCaida("/v1/interno/negocios/9/estudiantes-que-trabajaron");

        assertThat(postulaciones.notaDelNegocio(9).promedio()).isEqualTo(new BigDecimal("4.5"));
        assertThat(postulaciones.estudiantesQueTrabajaron(9)).isEqualTo(4);
    }
}
