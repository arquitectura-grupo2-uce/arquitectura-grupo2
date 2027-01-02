package ec.edu.uce.camello.postulaciones;

import java.time.Clock;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import ec.edu.uce.camello.clientes.CuentasRemotas;
import ec.edu.uce.camello.clientes.OfertasRemotas;
import ec.edu.uce.camello.cuentas.DatosDelPostulante;
import ec.edu.uce.camello.cuentas.dominio.Rol;
import ec.edu.uce.camello.cuentas.seguridad.SesionAutenticada;
import ec.edu.uce.camello.errores.CodigoDeError;
import ec.edu.uce.camello.errores.ErrorDeNegocio;
import ec.edu.uce.camello.eventos.EventosDePostulaciones;
import ec.edu.uce.camello.ofertas.Oferta;

@Service
public class TrabajoServicio {

    private final TrabajoRepositorio trabajos;
    private final CalificacionRepositorio calificaciones;
    private final OfertasRemotas ofertas;
    private final CuentasRemotas cuentas;
    private final EventosDePostulaciones eventos;
    private final TransactionTemplate transacciones;
    private final Clock reloj;

    public TrabajoServicio(
            TrabajoRepositorio trabajos,
            CalificacionRepositorio calificaciones,
            OfertasRemotas ofertas,
            CuentasRemotas cuentas,
            EventosDePostulaciones eventos,
            TransactionTemplate transacciones,
            Clock reloj) {
        this.trabajos = trabajos;
        this.calificaciones = calificaciones;
        this.ofertas = ofertas;
        this.cuentas = cuentas;
        this.eventos = eventos;
        this.transacciones = transacciones;
        this.reloj = reloj;
    }

    public List<Trabajo> listarTrabajos(SesionAutenticada sesion, EstadoDeTrabajo estado) {
        List<TrabajoGuardado> guardados = sesion.rol() == Rol.ESTUDIANTE
                ? trabajos.delEstudiante(sesion.cuentaId())
                : trabajos.deLasOfertas(ofertas.idsDelNegocio(sesion.cuentaId()));
        List<Long> ofertaIds = guardados.stream().map(TrabajoGuardado::ofertaId).distinct().toList();
        Map<Long, Oferta> susOfertas = ofertas.buscarOfertas(ofertaIds);
        return guardados.stream()
                .filter(trabajo -> estado == null || trabajo.estado() == estado)
                .filter(trabajo -> susOfertas.containsKey(trabajo.ofertaId()))
                .map(trabajo -> armarTrabajo(trabajo, susOfertas.get(trabajo.ofertaId()), sesion.rol()))
                .toList();
    }

    /**
     * Al terminar, el evento TrabajoTerminado avisa a Emparejamiento para que
     * libere el horario y sume la experiencia. Se guarda en la misma transacción
     * local que el cambio de estado.
     */
    public Trabajo avanzarTrabajo(SesionAutenticada sesion, long trabajoId, EstadoDeTrabajo siguiente) {
        TrabajoGuardado trabajo = trabajos.buscarPorId(trabajoId).orElseThrow(TrabajoServicio::noExiste);
        Oferta oferta = ofertas.buscarOferta(trabajo.ofertaId());
        if (oferta.negocioId() != sesion.cuentaId()) {
            throw sinPermiso();
        }
        boolean esDeUnSoloDia = oferta.turno().esDeUnSoloDia();
        if (!trabajo.estado().puedePasarA(siguiente, esDeUnSoloDia)) {
            throw cambioNoPermitido(trabajo.estado());
        }
        // Se piden a Cuentas antes de confirmar para no fallar después de guardar el cambio.
        DatosDelPostulante estudiante = cuentas.buscarPostulante(trabajo.estudianteId());
        String direccion = cuentas.buscarDireccion(oferta.negocioId());
        transacciones.executeWithoutResult(estado -> {
            TrabajoGuardado actual = trabajos.buscarParaCambiar(trabajoId)
                    .orElseThrow(TrabajoServicio::noExiste);
            if (!actual.estado().puedePasarA(siguiente, esDeUnSoloDia)) {
                throw cambioNoPermitido(actual.estado());
            }
            if (siguiente == EstadoDeTrabajo.EN_CURSO) {
                trabajos.empezar(trabajoId, reloj.instant());
            } else {
                trabajos.terminar(trabajoId, reloj.instant());
                eventos.encolarTrabajoTerminado(actual, oferta);
            }
        });
        return armarTrabajo(exigirTrabajo(trabajoId), oferta, sesion.rol(), estudiante, direccion);
    }

    /** Devuelve el trabajo solo si la cuenta es del estudiante o del negocio. */
    TrabajoGuardado buscarTrabajoDe(SesionAutenticada sesion, long trabajoId) {
        TrabajoGuardado trabajo = exigirTrabajo(trabajoId);
        long participante = sesion.rol() == Rol.ESTUDIANTE
                ? trabajo.estudianteId()
                : ofertas.buscarOferta(trabajo.ofertaId()).negocioId();
        if (participante != sesion.cuentaId()) {
            throw sinPermiso();
        }
        return trabajo;
    }

    private Trabajo armarTrabajo(TrabajoGuardado trabajo, Oferta oferta, Rol rol) {
        return armarTrabajo(
                trabajo,
                oferta,
                rol,
                cuentas.buscarPostulante(trabajo.estudianteId()),
                cuentas.buscarDireccion(oferta.negocioId()));
    }

    private Trabajo armarTrabajo(
            TrabajoGuardado trabajo,
            Oferta oferta,
            Rol rol,
            DatosDelPostulante estudiante,
            String direccion) {
        return new Trabajo(
                trabajo.id(),
                trabajo.estado(),
                oferta,
                new Trabajo.EstudianteDelTrabajo(
                        estudiante.id(), estudiante.nombre(), estudiante.fotoUrl()),
                direccion,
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

    private static ErrorDeNegocio cambioNoPermitido(EstadoDeTrabajo estadoActual) {
        return new ErrorDeNegocio(CodigoDeError.CAMBIO_NO_PERMITIDO,
                estadoActual == EstadoDeTrabajo.TERMINADO
                        ? "Un trabajo terminado no se puede reabrir."
                        : "Ese cambio no se puede hacer ahora.");
    }
}
