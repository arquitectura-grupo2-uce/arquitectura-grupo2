package ec.edu.uce.camello.aplicacion.postulaciones;

import static ec.edu.uce.camello.aplicacion.CamelloEnMemoria.DANI;
import static ec.edu.uce.camello.aplicacion.CamelloEnMemoria.LIBRERIA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ec.edu.uce.camello.aplicacion.CamelloEnMemoria;
import ec.edu.uce.camello.dominio.cuentas.Rol;
import ec.edu.uce.camello.dominio.emparejamiento.Afinidad;
import ec.edu.uce.camello.dominio.errores.CodigoDeError;
import ec.edu.uce.camello.dominio.errores.ErrorDeNegocio;
import ec.edu.uce.camello.dominio.postulaciones.EstadoDePostulacion;
import ec.edu.uce.camello.dominio.postulaciones.EstadoDeTrabajo;
import ec.edu.uce.camello.dominio.postulaciones.Etiqueta;
import ec.edu.uce.camello.dominio.postulaciones.PostulacionEnviada;
import ec.edu.uce.camello.dominio.postulaciones.PostulacionRecibida;
import ec.edu.uce.camello.dominio.postulaciones.Trabajo;

/** Usa los casos de uso por sus puertos de entrada. No necesita Spring, Docker ni base de datos. */
class RecorridoEnMemoriaTest {

    private static final long SOPORTE = 10;
    private static final long INVENTARIO = 11;

    private CamelloEnMemoria camello;

    @BeforeEach
    void publicarOfertas() {
        camello = new CamelloEnMemoria();
        camello.publicar(SOPORTE, "Soporte técnico", "LUNES", 10, 12);
        camello.publicar(INVENTARIO, "Inventario", "LUNES", 11, 13);
    }

    @Test
    void postularGuardaLaAfinidadDeEseMomento() {
        PostulacionEnviada enviada = camello.postular.postular(DANI, SOPORTE);

        assertThat(enviada.estado()).isEqualTo(EstadoDePostulacion.ENVIADA);
        assertThat(enviada.afinidad()).isEqualTo(new Afinidad(40, 12, 19, 15));
        assertThat(camello.postulaciones.listarEnviadas(DANI, null)).containsExactly(enviada);
    }

    @Test
    void noSePostulaDosVecesALaMismaOferta() {
        camello.postular.postular(DANI, SOPORTE);

        fallaCon(CodigoDeError.YA_POSTULASTE, () -> camello.postular.postular(DANI, SOPORTE));
    }

    @Test
    void noSePostulaSiChocaConUnaClase() {
        camello.publicar(12, "Atender la mañana", "LUNES", 8, 10);

        fallaCon(CodigoDeError.CHOCA_CON_HORARIO, () -> camello.postular.postular(DANI, 12));
    }

    @Test
    void aceptarCierraLaOfertaYOcupaElHorario() {
        aceptarADaniEn(SOPORTE);

        assertThat(camello.recomendaciones.ver(DANI, SOPORTE).oferta().estaCerrada()).isTrue();
        assertThat(camello.recomendaciones.ver(DANI, INVENTARIO).choque().con()).isEqualTo("Soporte técnico");
        fallaCon(CodigoDeError.CHOCA_CON_HORARIO, () -> camello.postular.postular(DANI, INVENTARIO));
    }

    @Test
    void deshacerLaAceptacionLiberaElHorarioYReabreLaOferta() {
        long postulacionId = aceptarADaniEn(SOPORTE);

        camello.decidir.decidir(LIBRERIA, postulacionId, EstadoDePostulacion.ENVIADA);

        assertThat(camello.trabajos.listarTrabajos(DANI, Rol.ESTUDIANTE, null)).isEmpty();
        assertThat(camello.recomendaciones.ver(DANI, INVENTARIO).choca()).isFalse();
        assertThat(camello.recomendaciones.ver(DANI, SOPORTE).oferta().estaCerrada()).isFalse();
    }

    @Test
    void noSeDeshaceSiElTrabajoYaEmpezo() {
        long postulacionId = aceptarADaniEn(SOPORTE);
        avanzar(EstadoDeTrabajo.EN_CURSO);

        fallaCon(CodigoDeError.CAMBIO_NO_PERMITIDO,
                () -> camello.decidir.decidir(LIBRERIA, postulacionId, EstadoDePostulacion.ENVIADA));
    }

    @Test
    void terminarLiberaElHorarioYSubeLaExperiencia() {
        aceptarADaniEn(SOPORTE);
        avanzar(EstadoDeTrabajo.EN_CURSO);
        avanzar(EstadoDeTrabajo.TERMINADO);

        assertThat(camello.recomendaciones.ver(DANI, INVENTARIO).choca()).isFalse();
        assertThat(camello.recomendaciones.ver(DANI, INVENTARIO).afinidad().experiencia()).isEqualTo(20);
        assertThat(camello.notas.estudiantesQueTrabajaron(LIBRERIA)).isEqualTo(1);
    }

    @Test
    void laNotaSeVeSoloCuandoLosDosCalifican() {
        aceptarADaniEn(SOPORTE);
        long trabajoId = avanzar(EstadoDeTrabajo.EN_CURSO).id();

        camello.calificar.calificar(
                LIBRERIA, Rol.EMPLEADOR, trabajoId, 5, List.of(Etiqueta.FUE_PUNTUAL), "Muy buen trabajo");
        assertThat(camello.notas.notaDelEstudiante(DANI).cantidad()).isZero();

        camello.calificar.calificar(
                DANI, Rol.ESTUDIANTE, trabajoId, 4, List.of(Etiqueta.PAGO_A_TIEMPO), null);
        assertThat(camello.notas.notaDelEstudiante(DANI).promedio()).isEqualTo(new BigDecimal("5.0"));
        assertThat(camello.notas.notaDelNegocio(LIBRERIA).promedio()).isEqualTo(new BigDecimal("4.0"));
        fallaCon(CodigoDeError.YA_CALIFICASTE, () -> camello.calificar.calificar(
                DANI, Rol.ESTUDIANTE, trabajoId, 3, List.of(), null));
    }

    private long aceptarADaniEn(long ofertaId) {
        long postulacionId = camello.postular.postular(DANI, ofertaId).id();
        PostulacionRecibida aceptada = camello.decidir.decidir(
                LIBRERIA, postulacionId, EstadoDePostulacion.ACEPTADA);
        assertThat(aceptada.postulante().nombre()).isEqualTo("Dani Paredes");
        return postulacionId;
    }

    private Trabajo avanzar(EstadoDeTrabajo siguiente) {
        long trabajoId = camello.trabajos.listarTrabajos(LIBRERIA, Rol.EMPLEADOR, null).getFirst().id();
        return camello.trabajos.avanzarTrabajo(LIBRERIA, Rol.EMPLEADOR, trabajoId, siguiente);
    }

    private static void fallaCon(CodigoDeError codigo, Runnable accion) {
        assertThatThrownBy(accion::run)
                .isInstanceOfSatisfying(ErrorDeNegocio.class,
                        error -> assertThat(error.codigo()).isEqualTo(codigo));
    }
}
