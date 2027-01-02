package ec.edu.uce.camello.postulaciones;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import ec.edu.uce.camello.clientes.CuentasRemotas;
import ec.edu.uce.camello.clientes.EmparejamientoRemoto;
import ec.edu.uce.camello.clientes.OfertasRemotas;
import ec.edu.uce.camello.compartido.Evaluacion;
import ec.edu.uce.camello.cuentas.DatosDelPostulante;
import ec.edu.uce.camello.errores.CodigoDeError;
import ec.edu.uce.camello.errores.ErrorDeNegocio;
import ec.edu.uce.camello.eventos.EventosDePostulaciones;
import ec.edu.uce.camello.ofertas.Bloque;
import ec.edu.uce.camello.ofertas.Oferta;

@Service
public class PostulacionServicio {

    private static final Logger registro = LoggerFactory.getLogger(PostulacionServicio.class);

    private final PostulacionRepositorio postulaciones;
    private final OfertaAceptadaRepositorio ofertaAceptada;
    private final HorarioAceptadoRepositorio horarios;
    private final TrabajoRepositorio trabajos;
    private final NotaRepositorio notas;
    private final OfertasRemotas ofertas;
    private final EmparejamientoRemoto emparejamiento;
    private final CuentasRemotas cuentas;
    private final EventosDePostulaciones eventos;
    private final TransactionTemplate transacciones;

    public PostulacionServicio(
            PostulacionRepositorio postulaciones,
            OfertaAceptadaRepositorio ofertaAceptada,
            HorarioAceptadoRepositorio horarios,
            TrabajoRepositorio trabajos,
            NotaRepositorio notas,
            OfertasRemotas ofertas,
            EmparejamientoRemoto emparejamiento,
            CuentasRemotas cuentas,
            EventosDePostulaciones eventos,
            TransactionTemplate transacciones) {
        this.postulaciones = postulaciones;
        this.ofertaAceptada = ofertaAceptada;
        this.horarios = horarios;
        this.trabajos = trabajos;
        this.notas = notas;
        this.ofertas = ofertas;
        this.emparejamiento = emparejamiento;
        this.cuentas = cuentas;
        this.eventos = eventos;
        this.transacciones = transacciones;
    }

    public PostulacionEnviada postular(long estudianteId, long ofertaId) {
        Oferta oferta = ofertas.buscarOferta(ofertaId);
        Evaluacion evaluacion = emparejamiento.evaluar(estudianteId, ofertaId);
        if (postulaciones.yaPostulo(ofertaId, estudianteId)) {
            throw yaPostulaste();
        }
        if (oferta.estaCerrada()) {
            throw new ErrorDeNegocio(CodigoDeError.OFERTA_CERRADA, "Ya eligieron a otra persona.");
        }
        if (evaluacion.choca()) {
            throw new ErrorDeNegocio(CodigoDeError.CHOCA_CON_HORARIO,
                    "Choca con " + evaluacion.choque().con() + ".");
        }
        try {
            long postulacionId = postulaciones.crear(ofertaId, estudianteId, evaluacion.afinidad());
            return PostulacionEnviada.crear(exigirPostulacion(postulacionId), oferta);
        } catch (DuplicateKeyException error) {
            throw yaPostulaste();
        }
    }

    public List<PostulacionEnviada> listarEnviadas(long estudianteId, EstadoDePostulacion estado) {
        List<Postulacion> enviadas = postulaciones.enviadasPor(estudianteId).stream()
                .filter(postulacion -> estado == null || postulacion.estado() == estado)
                .toList();
        Map<Long, Oferta> susOfertas = ofertas.buscarOfertas(
                enviadas.stream().map(Postulacion::ofertaId).toList());
        return enviadas.stream()
                .filter(postulacion -> susOfertas.containsKey(postulacion.ofertaId()))
                .map(postulacion -> PostulacionEnviada.crear(
                        postulacion, susOfertas.get(postulacion.ofertaId())))
                .toList();
    }

    public List<PostulacionRecibida> listarRecibidas(long empleadorId, long ofertaId) {
        exigirQueSeaSuya(ofertas.buscarOferta(ofertaId), empleadorId);
        return postulaciones.recibidasEn(ofertaId).stream().map(this::conPostulante).toList();
    }

    /**
     * Decide una postulación sin una transacción única entre servicios:
     * primero se consulta Ofertas y Emparejamiento por HTTP (si alguno no responde,
     * no se cambia nada); después se guarda el cambio y el evento en la misma
     * transacción local (bandeja de salida), y los demás servicios se enteran por mensaje.
     */
    public PostulacionRecibida decidir(long empleadorId, long postulacionId, EstadoDePostulacion decision) {
        Postulacion postulacion = exigirPostulacion(postulacionId);
        Oferta oferta = ofertas.buscarOferta(postulacion.ofertaId());
        exigirQueSeaSuya(oferta, empleadorId);

        if (!postulacion.estado().puedePasarA(decision)) {
            throw cambioNoPermitido("Ese cambio ya no se puede hacer.");
        }
        if (decision == EstadoDePostulacion.ACEPTADA) {
            Evaluacion evaluacion = emparejamiento.evaluar(postulacion.estudianteId(), oferta.id());
            if (evaluacion.choca()) {
                // El horario del estudiante es privado: no se dice con qué choca.
                throw new ErrorDeNegocio(CodigoDeError.CHOCA_CON_HORARIO,
                        "Este estudiante ya no tiene libre ese horario.");
            }
        }
        // Se prepara la respuesta antes de confirmar: si Cuentas no responde,
        // la petición termina en 503 sin haber cambiado ningún dato.
        Postulante postulante = armarPostulante(
                cuentas.buscarPostulante(postulacion.estudianteId()), postulacion.estudianteId());
        if (decision == EstadoDePostulacion.ACEPTADA) {
            transacciones.executeWithoutResult(
                    estado -> aceptar(postulacionId, postulacion.estudianteId(), oferta));
        } else if (postulacion.estado() == EstadoDePostulacion.ACEPTADA) {
            transacciones.executeWithoutResult(
                    estado -> deshacerAceptacion(postulacionId, postulacion.estudianteId(), oferta));
        } else {
            transacciones.executeWithoutResult(
                    estado -> postulaciones.cambiarEstado(postulacionId, decision));
        }
        return PostulacionRecibida.crear(exigirPostulacion(postulacionId), postulante);
    }

    private void aceptar(long postulacionId, long estudianteId, Oferta oferta) {
        // Primero se bloquean las postulaciones del estudiante: si dos negocios
        // lo aceptan a la vez, el segundo espera y revisa el horario ya actualizado.
        postulaciones.bloquearDeEstudiante(estudianteId);
        Postulacion postulacion = postulaciones.buscarParaCambiar(postulacionId)
                .orElseThrow(PostulacionServicio::noExiste);
        if (postulacion.estado() != EstadoDePostulacion.ENVIADA) {
            throw cambioNoPermitido("Ese cambio ya no se puede hacer.");
        }
        if (oferta.estaCerrada() || ofertaAceptada.estaAceptada(oferta.id())) {
            throw new ErrorDeNegocio(CodigoDeError.OFERTA_CERRADA, "Ya elegiste a otra persona.");
        }
        // El evento de una aceptación anterior puede no haber llegado todavía a
        // Emparejamiento, así que también se revisa el horario en esta base.
        if (chocaConOtroTrabajoAceptado(estudianteId, oferta)) {
            throw new ErrorDeNegocio(CodigoDeError.CHOCA_CON_HORARIO,
                    "Este estudiante ya no tiene libre ese horario.");
        }
        try {
            ofertaAceptada.ocupar(oferta.id(), postulacionId);
        } catch (DuplicateKeyException yaElegida) {
            throw new ErrorDeNegocio(CodigoDeError.OFERTA_CERRADA, "Ya elegiste a otra persona.");
        }
        postulaciones.cambiarEstado(postulacionId, EstadoDePostulacion.ACEPTADA);
        long trabajoId = trabajos.crear(postulacionId);
        horarios.guardar(trabajoId, estudianteId, oferta.turno());
        eventos.encolarPostulacionAceptada(postulacion, oferta, trabajoId);
    }

    private boolean chocaConOtroTrabajoAceptado(long estudianteId, Oferta oferta) {
        Bloque bloque = Bloque.de(oferta.turno());
        return horarios.ocupadosPor(estudianteId).stream()
                .map(Bloque::de)
                .anyMatch(bloque::chocaCon);
    }

    private void deshacerAceptacion(long postulacionId, long estudianteId, Oferta oferta) {
        postulaciones.bloquearDeEstudiante(estudianteId);
        Postulacion postulacion = postulaciones.buscarParaCambiar(postulacionId)
                .orElseThrow(PostulacionServicio::noExiste);
        if (postulacion.estado() != EstadoDePostulacion.ACEPTADA) {
            throw cambioNoPermitido("Ese cambio ya no se puede hacer.");
        }
        TrabajoGuardado trabajo = trabajos.buscarPorPostulacion(postulacionId)
                .orElseThrow(() -> cambioNoPermitido("El trabajo ya empezó."));
        if (!trabajos.borrarSinEmpezar(postulacionId)) {
            throw cambioNoPermitido("El trabajo ya empezó.");
        }
        ofertaAceptada.liberar(postulacionId);
        postulaciones.cambiarEstado(postulacionId, EstadoDePostulacion.ENVIADA);
        eventos.encolarEleccionDeshecha(postulacion, oferta, trabajo.id());
    }

    private PostulacionRecibida conPostulante(Postulacion postulacion) {
        long estudianteId = postulacion.estudianteId();
        return PostulacionRecibida.crear(postulacion,
                armarPostulante(cuentas.buscarPostulante(estudianteId), estudianteId));
    }

    private Postulante armarPostulante(DatosDelPostulante datos, long estudianteId) {
        return new Postulante(
                datos.id(), datos.nombre(), datos.carrera(), datos.semestre(), datos.fotoUrl(),
                datos.habilidades(), notas.notaDelEstudiante(estudianteId), historialDe(estudianteId));
    }

    private List<Postulante.TrabajoTerminado> historialDe(long estudianteId) {
        Map<Long, BigDecimal> terminados = notas.notasPorOfertaTerminada(estudianteId);
        if (terminados.isEmpty()) {
            return List.of();
        }
        Map<Long, Oferta> susOfertas;
        try {
            susOfertas = ofertas.buscarOfertas(terminados.keySet());
        } catch (ErrorDeNegocio error) {
            if (error.codigo() == CodigoDeError.SERVICIO_NO_DISPONIBLE) {
                registro.warn("Ofertas no respondió al armar el historial del estudiante {}; se omite.",
                        estudianteId);
                return List.of();
            }
            throw error;
        }
        return terminados.entrySet().stream()
                .filter(terminado -> susOfertas.containsKey(terminado.getKey()))
                .map(terminado -> new Postulante.TrabajoTerminado(
                        susOfertas.get(terminado.getKey()).titulo(), terminado.getValue()))
                .toList();
    }

    private Postulacion exigirPostulacion(long postulacionId) {
        return postulaciones.buscarPorId(postulacionId).orElseThrow(PostulacionServicio::noExiste);
    }

    private static void exigirQueSeaSuya(Oferta oferta, long empleadorId) {
        if (oferta.negocioId() != empleadorId) {
            throw new ErrorDeNegocio(CodigoDeError.SIN_PERMISO, "Esta acción no te corresponde.");
        }
    }

    private static ErrorDeNegocio noExiste() {
        return new ErrorDeNegocio(CodigoDeError.NO_EXISTE, "No encontramos lo que buscas.");
    }

    private static ErrorDeNegocio yaPostulaste() {
        return new ErrorDeNegocio(CodigoDeError.YA_POSTULASTE, "Ya postulaste a este trabajo.");
    }

    private static ErrorDeNegocio cambioNoPermitido(String detalle) {
        return new ErrorDeNegocio(CodigoDeError.CAMBIO_NO_PERMITIDO, detalle);
    }
}
