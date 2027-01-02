package ec.edu.uce.camello.adaptador.salida;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;

import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.PostulacionRepositorio;
import ec.edu.uce.camello.dominio.emparejamiento.Afinidad;
import ec.edu.uce.camello.dominio.errores.CodigoDeError;
import ec.edu.uce.camello.dominio.errores.ErrorDeNegocio;
import ec.edu.uce.camello.dominio.postulaciones.EstadoDePostulacion;
import ec.edu.uce.camello.dominio.postulaciones.Postulacion;

/**
 * Lo que debe cumplir cualquier adaptador de este puerto. Cada uno hereda las mismas pruebas.
 * {@code @Transactional} va aquí porque Spring lo busca donde está escrita la prueba: sin él, los datos
 * de la versión de PostgreSQL se quedarían en la base. En memoria no hace nada.
 */
@Transactional
public interface ContratoDePostulacionRepositorio {

    Afinidad BAJA = new Afinidad(12, 12, 6, 4);
    Afinidad ALTA = new Afinidad(40, 25, 20, 15);

    PostulacionRepositorio repositorio();

    long crearEstudiante();

    long crearOferta();

    @Test
    default void unaPostulacionNuevaQuedaEnviada() {
        long oferta = crearOferta();
        long estudiante = crearEstudiante();

        long id = repositorio().crear(oferta, estudiante, ALTA);

        Postulacion guardada = repositorio().buscarPorId(id).orElseThrow();
        assertThat(guardada.estado()).isEqualTo(EstadoDePostulacion.ENVIADA);
        assertThat(guardada.afinidad()).isEqualTo(ALTA);
        assertThat(repositorio().yaPostulo(oferta, estudiante)).isTrue();
    }

    @Test
    default void noGuardaDosVecesLaMisma() {
        long oferta = crearOferta();
        long estudiante = crearEstudiante();
        repositorio().crear(oferta, estudiante, ALTA);

        assertThatThrownBy(() -> repositorio().crear(oferta, estudiante, BAJA))
                .isInstanceOfSatisfying(ErrorDeNegocio.class,
                        error -> assertThat(error.codigo()).isEqualTo(CodigoDeError.YA_POSTULASTE));
    }

    @Test
    default void lasRecibidasVanDeMayorAMenorAfinidad() {
        long oferta = crearOferta();
        long baja = repositorio().crear(oferta, crearEstudiante(), BAJA);
        long alta = repositorio().crear(oferta, crearEstudiante(), ALTA);

        assertThat(repositorio().recibidasEn(oferta)).extracting(Postulacion::id).containsExactly(alta, baja);
    }

    @Test
    default void lasEnviadasVanDeLaMasNuevaALaMasAntigua() {
        long estudiante = crearEstudiante();
        long primera = repositorio().crear(crearOferta(), estudiante, ALTA);
        long segunda = repositorio().crear(crearOferta(), estudiante, BAJA);

        assertThat(repositorio().enviadasPor(estudiante))
                .extracting(Postulacion::id).containsExactly(segunda, primera);
    }

    @Test
    default void cambiarElEstadoNoTocaLoDemas() {
        long id = repositorio().crear(crearOferta(), crearEstudiante(), ALTA);

        repositorio().cambiarEstado(id, EstadoDePostulacion.RECHAZADA);

        Postulacion guardada = repositorio().buscarPorId(id).orElseThrow();
        assertThat(guardada.estado()).isEqualTo(EstadoDePostulacion.RECHAZADA);
        assertThat(guardada.afinidad()).isEqualTo(ALTA);
    }
}
