package ec.edu.uce.camello.aplicacion.postulaciones;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.entrada.ConsultarRecomendaciones;
import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.entrada.ReservarHorario;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.BandejaDeSalida;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.ConsultaDeParticipantes;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.GestionDeOfertas;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.HorarioAceptadoRepositorio;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.NotaRepositorio;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.PostulacionRepositorio;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.TrabajoRepositorio;
import ec.edu.uce.camello.aplicacion.comun.puerto.salida.Transaccion;
import ec.edu.uce.camello.dominio.cuentas.DatosDelPostulante;
import ec.edu.uce.camello.dominio.cuentas.Nota;
import ec.edu.uce.camello.dominio.cuentas.NotaDelNegocio;
import ec.edu.uce.camello.dominio.cuentas.Rol;
import ec.edu.uce.camello.dominio.emparejamiento.Afinidad;
import ec.edu.uce.camello.dominio.emparejamiento.Bloque;
import ec.edu.uce.camello.dominio.emparejamiento.Choque;
import ec.edu.uce.camello.dominio.emparejamiento.FiltroDeRecomendaciones;
import ec.edu.uce.camello.dominio.emparejamiento.PaginaDeRecomendaciones;
import ec.edu.uce.camello.dominio.emparejamiento.Recomendacion;
import ec.edu.uce.camello.dominio.emparejamiento.TipoDeOcupacion;
import ec.edu.uce.camello.dominio.errores.CodigoDeError;
import ec.edu.uce.camello.dominio.errores.ErrorDeNegocio;
import ec.edu.uce.camello.dominio.ofertas.Oferta;
import ec.edu.uce.camello.dominio.ofertas.Turno;
import ec.edu.uce.camello.dominio.postulaciones.EstadoDePostulacion;
import ec.edu.uce.camello.dominio.postulaciones.EstadoDeTrabajo;
import ec.edu.uce.camello.dominio.postulaciones.Postulacion;
import ec.edu.uce.camello.dominio.postulaciones.PostulacionEnviada;
import ec.edu.uce.camello.dominio.postulaciones.PostulacionRecibida;
import ec.edu.uce.camello.dominio.postulaciones.TrabajoGuardado;

class PostulacionServicioTest {

    private static final long ESTUDIANTE = 10L;
    private static final long NEGOCIO = 20L;
    private static final long OTRO_NEGOCIO = 21L;
    private static final long OFERTA = 30L;
    private static final Afinidad AFINIDAD = new Afinidad(40, 12, 19, 10);

    private PostulacionesFalsas postulaciones;
    private TrabajosFalsos trabajos;
    private HorariosAceptadosFalsos horariosAceptados;
    private BandejaFalsa bandeja;
    private OfertasFalsas ofertas;
    private RecomendacionesFalsas recomendaciones;
    private HorarioFalso horario;
    private PostulacionServicio servicio;

    @BeforeEach
    void preparar() {
        postulaciones = new PostulacionesFalsas();
        trabajos = new TrabajosFalsos();
        horariosAceptados = new HorariosAceptadosFalsos();
        ofertas = new OfertasFalsas();
        ofertas.guardar(oferta(OFERTA, NEGOCIO, Oferta.PUBLICADA));
        recomendaciones = new RecomendacionesFalsas();
        horario = new HorarioFalso();
        bandeja = new BandejaFalsa();
        servicio = new PostulacionServicio(
                postulaciones,
                trabajos,
                horariosAceptados,
                bandeja,
                new NotasFalsas(),
                ofertas,
                recomendaciones,
                horario,
                new ParticipantesFalsos(),
                new Transaccion() {
                    @Override
                    public <T> T ejecutar(Supplier<T> accion) {
                        return accion.get();
                    }
                });
    }

    @Test
    void postularGuardaLaPostulacionConSuAfinidad() {
        PostulacionEnviada enviada = servicio.postular(ESTUDIANTE, OFERTA);

        assertThat(enviada.estado()).isEqualTo(EstadoDePostulacion.ENVIADA);
        assertThat(enviada.ofertaId()).isEqualTo(OFERTA);
        assertThat(enviada.afinidad()).isEqualTo(AFINIDAD);
        assertThat(enviada.oferta().id()).isEqualTo(OFERTA);
        assertThat(postulaciones.enviadasPor(ESTUDIANTE)).hasSize(1);
    }

    @Test
    void noPermitePostularSiChocaConElHorario() {
        recomendaciones.choque = new Choque(TipoDeOcupacion.CLASE, "Programación Web");

        assertThatThrownBy(() -> servicio.postular(ESTUDIANTE, OFERTA))
                .isInstanceOf(ErrorDeNegocio.class)
                .satisfies(error -> {
                    ErrorDeNegocio negocio = (ErrorDeNegocio) error;
                    assertThat(negocio.codigo()).isEqualTo(CodigoDeError.CHOCA_CON_HORARIO);
                    assertThat(negocio.getMessage()).isEqualTo("Choca con Programación Web.");
                });
        assertThat(postulaciones.enviadasPor(ESTUDIANTE)).isEmpty();
    }

    @Test
    void noPermitePostularDosVecesALaMismaOferta() {
        servicio.postular(ESTUDIANTE, OFERTA);

        assertThatThrownBy(() -> servicio.postular(ESTUDIANTE, OFERTA))
                .isInstanceOf(ErrorDeNegocio.class)
                .satisfies(error -> {
                    ErrorDeNegocio negocio = (ErrorDeNegocio) error;
                    assertThat(negocio.codigo()).isEqualTo(CodigoDeError.YA_POSTULASTE);
                    assertThat(negocio.getMessage()).isEqualTo("Ya postulaste a este trabajo.");
                });
    }

    @Test
    void noPermitePostularCuandoYaHayUnaPostulacionAceptada() {
        long aceptada = servicio.postular(ESTUDIANTE + 1, OFERTA).id();
        servicio.decidir(NEGOCIO, aceptada, EstadoDePostulacion.ACEPTADA);

        assertThatThrownBy(() -> servicio.postular(ESTUDIANTE, OFERTA))
                .isInstanceOf(ErrorDeNegocio.class)
                .satisfies(error -> {
                    ErrorDeNegocio negocio = (ErrorDeNegocio) error;
                    assertThat(negocio.codigo()).isEqualTo(CodigoDeError.OFERTA_CERRADA);
                    assertThat(negocio.getMessage()).isEqualTo("Ya eligieron a otra persona.");
                });
    }

    @Test
    void permitePostularSiOfertasAunLaVeCerradaPeroPostulacionesNoTieneAceptada() {
        ofertas.cerrarOferta(OFERTA);

        PostulacionEnviada enviada = servicio.postular(ESTUDIANTE, OFERTA);

        assertThat(enviada.ofertaId()).isEqualTo(OFERTA);
    }

    @Test
    void aceptarCreaElTrabajoOcupaElHorarioYCierraLaOferta() {
        long postulacionId = servicio.postular(ESTUDIANTE, OFERTA).id();

        PostulacionRecibida aceptada = servicio.decidir(NEGOCIO, postulacionId, EstadoDePostulacion.ACEPTADA);

        assertThat(aceptada.estado()).isEqualTo(EstadoDePostulacion.ACEPTADA);
        assertThat(aceptada.postulante().nombre()).isEqualTo("Dani Paredes");
        assertThat(trabajos.guardados).hasSize(1);
        assertThat(horario.trabajoOcupado).isEqualTo(trabajos.guardados.getFirst().id());
        assertThat(ofertas.buscarOferta(OFERTA).estaCerrada()).isTrue();
    }

    @Test
    void noAceptaSiElEstudianteYaNoCabeEnEseHorario() {
        long postulacionId = servicio.postular(ESTUDIANTE, OFERTA).id();
        horario.cabe = false;

        assertThatThrownBy(() -> servicio.decidir(NEGOCIO, postulacionId, EstadoDePostulacion.ACEPTADA))
                .isInstanceOf(ErrorDeNegocio.class)
                .satisfies(error -> {
                    ErrorDeNegocio negocio = (ErrorDeNegocio) error;
                    assertThat(negocio.codigo()).isEqualTo(CodigoDeError.CHOCA_CON_HORARIO);
                    assertThat(negocio.getMessage()).isEqualTo("Este estudiante ya no tiene libre ese horario.");
                });
        assertThat(trabajos.guardados).isEmpty();
        assertThat(ofertas.buscarOferta(OFERTA).estaCerrada()).isFalse();
    }

    @Test
    void noAceptaUnaPostulacionDeUnaOfertaDeOtroNegocio() {
        long postulacionId = servicio.postular(ESTUDIANTE, OFERTA).id();

        assertThatThrownBy(() -> servicio.decidir(OTRO_NEGOCIO, postulacionId, EstadoDePostulacion.ACEPTADA))
                .isInstanceOf(ErrorDeNegocio.class)
                .satisfies(error -> {
                    ErrorDeNegocio negocio = (ErrorDeNegocio) error;
                    assertThat(negocio.codigo()).isEqualTo(CodigoDeError.SIN_PERMISO);
                    assertThat(negocio.getMessage()).isEqualTo("Esta acción no te corresponde.");
                });
        assertThat(postulaciones.buscarPorId(postulacionId).orElseThrow().estado())
                .isEqualTo(EstadoDePostulacion.ENVIADA);
        assertThat(trabajos.guardados).isEmpty();
    }

    private static Oferta oferta(long id, long negocioId, String estado) {
        return new Oferta(
                id,
                estado,
                negocioId,
                "Cafetería Central",
                "La Gasca",
                "Página web de la cafetería",
                "Crear una página informativa.",
                List.of("Diseñar portada"),
                "PAGINAS_WEB",
                List.of("Páginas web"),
                new Turno("SEMANAL", "MARTES", null, LocalTime.of(14, 0), LocalTime.of(18, 0)),
                BigDecimal.valueOf(15),
                BigDecimal.valueOf(60),
                "EFECTIVO",
                null,
                Instant.parse("2027-01-01T10:00:00Z"));
    }

    private static final class PostulacionesFalsas implements PostulacionRepositorio {
        private long secuencia = 1;
        private final Map<Long, Postulacion> datos = new HashMap<>();

        @Override
        public long crear(long ofertaId, long estudianteId, Afinidad afinidad) {
            long id = secuencia++;
            datos.put(id, new Postulacion(
                    id, ofertaId, estudianteId, EstadoDePostulacion.ENVIADA,
                    afinidad, Instant.parse("2027-01-10T10:00:00Z")));
            return id;
        }

        @Override
        public boolean yaPostulo(long ofertaId, long estudianteId) {
            return datos.values().stream()
                    .anyMatch(p -> p.ofertaId() == ofertaId && p.estudianteId() == estudianteId);
        }

        @Override
        public boolean tieneAceptada(long ofertaId) {
            return datos.values().stream()
                    .anyMatch(p -> p.ofertaId() == ofertaId && p.estado() == EstadoDePostulacion.ACEPTADA);
        }

        @Override
        public Optional<Postulacion> buscarPorId(long postulacionId) {
            return Optional.ofNullable(datos.get(postulacionId));
        }

        @Override
        public List<Postulacion> enviadasPor(long estudianteId) {
            return datos.values().stream().filter(p -> p.estudianteId() == estudianteId).toList();
        }

        @Override
        public List<Postulacion> recibidasEn(long ofertaId) {
            return datos.values().stream().filter(p -> p.ofertaId() == ofertaId).toList();
        }

        @Override
        public void cambiarEstado(long postulacionId, EstadoDePostulacion estado) {
            Postulacion actual = datos.get(postulacionId);
            datos.put(postulacionId, new Postulacion(
                    actual.id(), actual.ofertaId(), actual.estudianteId(),
                    estado, actual.afinidad(), actual.enviadaEn()));
        }
    }

    private static final class TrabajosFalsos implements TrabajoRepositorio {
        private long secuencia = 1;
        private final List<TrabajoGuardado> guardados = new ArrayList<>();

        @Override
        public long crear(long postulacionId) {
            long id = secuencia++;
            guardados.add(new TrabajoGuardado(id, OFERTA, ESTUDIANTE, EstadoDeTrabajo.POR_EMPEZAR, null));
            return id;
        }

        @Override
        public Optional<TrabajoGuardado> buscarPorId(long trabajoId) {
            return guardados.stream().filter(t -> t.id() == trabajoId).findFirst();
        }

        @Override
        public Optional<TrabajoGuardado> buscarParaCambiar(long trabajoId) {
            return buscarPorId(trabajoId);
        }

        @Override
        public List<TrabajoGuardado> delEstudiante(long estudianteId) {
            return List.of();
        }

        @Override
        public List<TrabajoGuardado> deLasOfertas(List<Long> ofertaIds) {
            return List.of();
        }

        @Override
        public void empezar(long trabajoId, Instant ahora) {
        }

        @Override
        public void terminar(long trabajoId, Instant ahora) {
        }

        @Override
        public Optional<Long> borrarSinEmpezar(long postulacionId) {
            return Optional.empty();
        }
    }

    private static final class HorariosAceptadosFalsos implements HorarioAceptadoRepositorio {
        @Override
        public void bloquearOfertaYEstudiante(long ofertaId, long estudianteId) {
        }

        @Override
        public void bloquearOferta(long ofertaId) {
        }

        @Override
        public List<Bloque> bloquesDe(long estudianteId) {
            return List.of();
        }

        @Override
        public void guardar(long trabajoId, long estudianteId, Turno turno) {
        }

        @Override
        public void borrar(long trabajoId) {
        }
    }

    private final class BandejaFalsa implements BandejaDeSalida {
        private final List<Runnable> pendientes = new ArrayList<>();

        @Override
        public void registrarAceptacion(
                long ofertaId, long estudianteId, long trabajoId, String titulo, Turno turno) {
            pendientes.add(() -> {
                horario.ocuparHorario(estudianteId, trabajoId, ofertas.buscarOferta(ofertaId));
                ofertas.cerrarOferta(ofertaId);
            });
        }

        @Override
        public void registrarDeshacer(long ofertaId, long trabajoId) {
            pendientes.add(() -> {
                horario.liberarHorario(trabajoId);
                ofertas.reabrirOferta(ofertaId);
            });
        }

        @Override
        public void registrarTerminado(
                long ofertaId, long estudianteId, long trabajoId, String categoria) {
            pendientes.add(() -> horario.registrarTrabajoTerminado(estudianteId, trabajoId, categoria));
        }

        @Override
        public void intentarEntregar() {
            pendientes.forEach(Runnable::run);
            pendientes.clear();
        }
    }

    private static final class NotasFalsas implements NotaRepositorio {
        @Override
        public Nota notaDelEstudiante(long estudianteId) {
            return new Nota(null, 0);
        }

        @Override
        public NotaDelNegocio notaDelNegocio(List<Long> ofertaIds) {
            return new NotaDelNegocio(null, 0);
        }

        @Override
        public int estudiantesQueTrabajaron(List<Long> ofertaIds) {
            return 0;
        }

        @Override
        public Map<Long, BigDecimal> notasPorOfertaTerminada(long estudianteId) {
            return Map.of();
        }
    }

    private static final class OfertasFalsas implements GestionDeOfertas {
        private final Map<Long, Oferta> datos = new HashMap<>();

        void guardar(Oferta oferta) {
            datos.put(oferta.id(), oferta);
        }

        @Override
        public Oferta buscarOferta(long ofertaId) {
            Oferta oferta = datos.get(ofertaId);
            if (oferta == null) {
                throw new ErrorDeNegocio(CodigoDeError.NO_EXISTE, "No encontramos lo que buscas.");
            }
            return oferta;
        }

        @Override
        public Map<Long, Oferta> buscarOfertas(Collection<Long> ofertaIds) {
            return ofertaIds.stream().distinct().collect(Collectors.toMap(id -> id, datos::get));
        }

        @Override
        public List<Long> idsDelNegocio(long negocioId) {
            return datos.values().stream().filter(o -> o.negocioId() == negocioId).map(Oferta::id).toList();
        }

        @Override
        public void cerrarOferta(long ofertaId) {
            cambiarEstado(ofertaId, Oferta.CERRADA);
        }

        @Override
        public void reabrirOferta(long ofertaId) {
            cambiarEstado(ofertaId, Oferta.PUBLICADA);
        }

        private void cambiarEstado(long ofertaId, String estado) {
            Oferta actual = buscarOferta(ofertaId);
            datos.put(ofertaId, new Oferta(
                    actual.id(), estado, actual.negocioId(), actual.nombreNegocio(), actual.barrio(),
                    actual.titulo(), actual.descripcion(), actual.tareas(), actual.categoria(),
                    actual.habilidades(), actual.turno(), actual.pagoPorDia(),
                    actual.pagoMensualEstimado(), actual.formaDePago(), actual.fotoUrl(),
                    actual.publicadaEn()));
        }
    }

    private final class RecomendacionesFalsas implements ConsultarRecomendaciones {
        private Choque choque;

        @Override
        public PaginaDeRecomendaciones listar(
                long estudianteId, FiltroDeRecomendaciones filtro, int pagina, int tamano) {
            return new PaginaDeRecomendaciones(pagina, tamano, 0, List.of());
        }

        @Override
        public Recomendacion ver(long estudianteId, long ofertaId) {
            return new Recomendacion(ofertas.buscarOferta(ofertaId), choque, AFINIDAD, true, false);
        }
    }

    private static final class HorarioFalso implements ReservarHorario {
        private boolean cabe = true;
        private long trabajoOcupado;

        @Override
        public boolean sigueCabiendo(long estudianteId, long ofertaId) {
            return cabe;
        }

        @Override
        public void ocuparHorario(long estudianteId, long trabajoId, Oferta oferta) {
            trabajoOcupado = trabajoId;
        }

        @Override
        public void liberarHorario(long trabajoId) {
            if (trabajoOcupado == trabajoId) {
                trabajoOcupado = 0L;
            }
        }

        @Override
        public void registrarTrabajoTerminado(long estudianteId, long trabajoId, String categoria) {
        }
    }

    private static final class ParticipantesFalsos implements ConsultaDeParticipantes {
        @Override
        public DatosDelPostulante buscarPostulante(long estudianteId) {
            return new DatosDelPostulante(
                    estudianteId, "Dani Paredes", "Sistemas de Información", 7,
                    "/fotos/dani.png", List.of("Páginas web"));
        }

        @Override
        public String buscarDireccion(long negocioId) {
            return "Calle de Prueba N12-34";
        }

        @Override
        public Rol buscarRol(long cuentaId) {
            return Rol.ESTUDIANTE;
        }
    }
}
