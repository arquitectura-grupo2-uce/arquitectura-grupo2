package ec.edu.uce.camello.aplicacion.postulaciones;

import java.time.Clock;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.entrada.ReservarHorario;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.entrada.GestionarTrabajos;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.CalificacionRepositorio;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.ConsultaDeParticipantes;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.GestionDeOfertas;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.TrabajoRepositorio;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.Transaccion;
import ec.edu.uce.camello.dominio.cuentas.DatosDelPostulante;
import ec.edu.uce.camello.dominio.cuentas.Rol;
import ec.edu.uce.camello.dominio.errores.CodigoDeError;
import ec.edu.uce.camello.dominio.errores.ErrorDeNegocio;
import ec.edu.uce.camello.dominio.ofertas.Oferta;
import ec.edu.uce.camello.dominio.postulaciones.EstadoDeTrabajo;
import ec.edu.uce.camello.dominio.postulaciones.PeriodoDeCalificacion;
import ec.edu.uce.camello.dominio.postulaciones.Trabajo;
import ec.edu.uce.camello.dominio.postulaciones.TrabajoGuardado;

public class TrabajoServicio implements GestionarTrabajos {

    private final TrabajoRepositorio trabajos;
    private final CalificacionRepositorio calificaciones;
    private final GestionDeOfertas ofertas;
    private final ReservarHorario horario;
    private final ConsultaDeParticipantes participantes;
    private final Transaccion transacciones;
    private final Clock reloj;

    public TrabajoServicio(
            TrabajoRepositorio trabajos,
            CalificacionRepositorio calificaciones,
            GestionDeOfertas ofertas,
            ReservarHorario horario,
            ConsultaDeParticipantes participantes,
            Transaccion transacciones,
            Clock reloj) {
        this.trabajos = trabajos;
        this.calificaciones = calificaciones;
        this.ofertas = ofertas;
        this.horario = horario;
        this.participantes = participantes;
        this.transacciones = transacciones;
        this.reloj = reloj;
    }

    @Override
    public List<Trabajo> listarTrabajos(long cuentaId, Rol rol, EstadoDeTrabajo estado) {
        List<TrabajoGuardado> guardados = rol == Rol.ESTUDIANTE
                ? trabajos.delEstudiante(cuentaId)
                : trabajos.deLasOfertas(ofertas.idsDelNegocio(cuentaId));
        Map<Long, Oferta> susOfertas = ofertas.buscarOfertas(
                guardados.stream().map(TrabajoGuardado::ofertaId).toList());
        return guardados.stream()
                .filter(trabajo -> estado == null || trabajo.estado() == estado)
                .map(trabajo -> armarTrabajo(trabajo, susOfertas.get(trabajo.ofertaId()), rol))
                .toList();
    }

    /** Al terminar, también se libera el horario y se suma la experiencia. Todo se guarda junto. */
    @Override
    public Trabajo avanzarTrabajo(long cuentaId, Rol rol, long trabajoId, EstadoDeTrabajo siguiente) {
        return transacciones.ejecutar(() -> {
            TrabajoGuardado trabajo = trabajos.buscarParaCambiar(trabajoId).orElseThrow(TrabajoServicio::noExiste);
            Oferta oferta = ofertas.buscarOferta(trabajo.ofertaId());
            if (oferta.negocioId() != cuentaId) {
                throw sinPermiso();
            }
            if (!trabajo.estado().puedePasarA(siguiente, oferta.turno().esDeUnSoloDia())) {
                throw new ErrorDeNegocio(CodigoDeError.CAMBIO_NO_PERMITIDO,
                        trabajo.estado() == EstadoDeTrabajo.TERMINADO
                                ? "Un trabajo terminado no se puede reabrir."
                                : "Ese cambio no se puede hacer ahora.");
            }
            if (siguiente == EstadoDeTrabajo.EN_CURSO) {
                trabajos.empezar(trabajoId, reloj.instant());
            } else {
                trabajos.terminar(trabajoId, reloj.instant());
                horario.registrarTrabajoTerminado(trabajo.estudianteId(), trabajoId, oferta.categoria());
            }
            return armarTrabajo(exigirTrabajo(trabajoId), oferta, rol);
        });
    }

    private Trabajo armarTrabajo(TrabajoGuardado trabajo, Oferta oferta, Rol rol) {
        DatosDelPostulante estudiante = participantes.buscarPostulante(trabajo.estudianteId());
        return new Trabajo(
                trabajo.id(),
                trabajo.estado(),
                oferta,
                new Trabajo.EstudianteDelTrabajo(
                        estudiante.id(), estudiante.nombre(), estudiante.fotoUrl()),
                participantes.buscarDireccion(oferta.negocioId()),
                puedeCalificar(trabajo, oferta, rol));
    }

    private boolean puedeCalificar(TrabajoGuardado trabajo, Oferta oferta, Rol rol) {
        Optional<YearMonth> periodo = PeriodoDeCalificacion.actual(trabajo, oferta.turno(), reloj.instant());
        return periodo.isPresent()
                && !calificaciones.yaCalifico(trabajo.id(), rol, periodo.get().toString());
    }

    private TrabajoGuardado exigirTrabajo(long trabajoId) {
        return trabajos.buscarPorId(trabajoId).orElseThrow(TrabajoServicio::noExiste);
    }

    private static ErrorDeNegocio noExiste() {
        return new ErrorDeNegocio(CodigoDeError.NO_EXISTE, "No encontramos lo que buscas.");
    }

    private static ErrorDeNegocio sinPermiso() {
        return new ErrorDeNegocio(CodigoDeError.SIN_PERMISO, "Esta acción no te corresponde.");
    }
}
