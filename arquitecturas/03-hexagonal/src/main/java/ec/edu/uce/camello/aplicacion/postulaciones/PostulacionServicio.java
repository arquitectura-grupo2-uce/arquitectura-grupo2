package ec.edu.uce.camello.aplicacion.postulaciones;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.entrada.ConsultarRecomendaciones;
import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.entrada.ReservarHorario;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.entrada.ConsultarPostulaciones;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.entrada.DecidirPostulacion;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.entrada.Postular;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.BandejaDeSalida;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.ConsultaDeParticipantes;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.GestionDeOfertas;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.HorarioAceptadoRepositorio;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.NotaRepositorio;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.PostulacionRepositorio;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.TrabajoRepositorio;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.Transaccion;
import ec.edu.uce.camello.dominio.cuentas.DatosDelPostulante;
import ec.edu.uce.camello.dominio.emparejamiento.Bloque;
import ec.edu.uce.camello.dominio.emparejamiento.Dia;
import ec.edu.uce.camello.dominio.emparejamiento.Recomendacion;
import ec.edu.uce.camello.dominio.errores.CodigoDeError;
import ec.edu.uce.camello.dominio.errores.ErrorDeNegocio;
import ec.edu.uce.camello.dominio.ofertas.Oferta;
import ec.edu.uce.camello.dominio.ofertas.Turno;
import ec.edu.uce.camello.dominio.postulaciones.EstadoDePostulacion;
import ec.edu.uce.camello.dominio.postulaciones.Postulacion;
import ec.edu.uce.camello.dominio.postulaciones.PostulacionEnviada;
import ec.edu.uce.camello.dominio.postulaciones.PostulacionRecibida;
import ec.edu.uce.camello.dominio.postulaciones.Postulante;

public class PostulacionServicio implements Postular, ConsultarPostulaciones, DecidirPostulacion {

    private final PostulacionRepositorio postulaciones;
    private final TrabajoRepositorio trabajos;
    private final HorarioAceptadoRepositorio horariosAceptados;
    private final BandejaDeSalida bandeja;
    private final NotaRepositorio notas;
    private final GestionDeOfertas ofertas;
    private final ConsultarRecomendaciones recomendaciones;
    private final ReservarHorario horario;
    private final ConsultaDeParticipantes participantes;
    private final Transaccion transacciones;

    public PostulacionServicio(
            PostulacionRepositorio postulaciones,
            TrabajoRepositorio trabajos,
            HorarioAceptadoRepositorio horariosAceptados,
            BandejaDeSalida bandeja,
            NotaRepositorio notas,
            GestionDeOfertas ofertas,
            ConsultarRecomendaciones recomendaciones,
            ReservarHorario horario,
            ConsultaDeParticipantes participantes,
            Transaccion transacciones) {
        this.postulaciones = postulaciones;
        this.trabajos = trabajos;
        this.horariosAceptados = horariosAceptados;
        this.bandeja = bandeja;
        this.notas = notas;
        this.ofertas = ofertas;
        this.recomendaciones = recomendaciones;
        this.horario = horario;
        this.participantes = participantes;
        this.transacciones = transacciones;
    }

    @Override
    public PostulacionEnviada postular(long estudianteId, long ofertaId) {
        return transacciones.ejecutar(() -> {
            horariosAceptados.bloquearOferta(ofertaId);
            Oferta oferta = ofertas.buscarOferta(ofertaId);
            Recomendacion recomendacion = recomendaciones.ver(estudianteId, ofertaId);
            if (postulaciones.yaPostulo(ofertaId, estudianteId)) {
                throw new ErrorDeNegocio(CodigoDeError.YA_POSTULASTE, "Ya postulaste a este trabajo.");
            }
            if (oferta.estaCerrada() || postulaciones.tieneAceptada(ofertaId)) {
                throw new ErrorDeNegocio(CodigoDeError.OFERTA_CERRADA, "Ya eligieron a otra persona.");
            }
            if (recomendacion.choca()) {
                throw new ErrorDeNegocio(CodigoDeError.CHOCA_CON_HORARIO,
                        "Choca con " + recomendacion.choque().con() + ".");
            }
            long postulacionId = postulaciones.crear(ofertaId, estudianteId, recomendacion.afinidad());
            return PostulacionEnviada.crear(exigirPostulacion(postulacionId), oferta);
        });
    }

    @Override
    public List<PostulacionEnviada> listarEnviadas(long estudianteId, EstadoDePostulacion estado) {
        List<Postulacion> enviadas = postulaciones.enviadasPor(estudianteId).stream()
                .filter(postulacion -> estado == null || postulacion.estado() == estado)
                .toList();
        Map<Long, Oferta> susOfertas = ofertas.buscarOfertas(
                enviadas.stream().map(Postulacion::ofertaId).toList());
        return enviadas.stream()
                .map(postulacion -> PostulacionEnviada.crear(
                        postulacion, susOfertas.get(postulacion.ofertaId())))
                .toList();
    }

    @Override
    public List<PostulacionRecibida> listarRecibidas(long empleadorId, long ofertaId) {
        exigirQueSeaSuya(ofertas.buscarOferta(ofertaId), empleadorId);
        return postulaciones.recibidasEn(ofertaId).stream().map(this::conPostulante).toList();
    }

    /** Guarda decisión, trabajo, horario y evento saliente en una transacción local y luego entrega. */
    @Override
    public PostulacionRecibida decidir(long empleadorId, long postulacionId, EstadoDePostulacion decision) {
        Postulacion inicial = exigirPostulacion(postulacionId);
        boolean requiereEntrega = decision == EstadoDePostulacion.ACEPTADA
                || inicial.estado() == EstadoDePostulacion.ACEPTADA;
        PostulacionRecibida resultado = transacciones.ejecutar(() -> {
            Postulacion actual = exigirPostulacion(postulacionId);
            horariosAceptados.bloquearOfertaYEstudiante(actual.ofertaId(), actual.estudianteId());

            Postulacion postulacion = exigirPostulacion(postulacionId);
            Oferta oferta = ofertas.buscarOferta(postulacion.ofertaId());
            exigirQueSeaSuya(oferta, empleadorId);

            if (!postulacion.estado().puedePasarA(decision)) {
                throw cambioNoPermitido("Ese cambio ya no se puede hacer.");
            }
            if (decision == EstadoDePostulacion.ACEPTADA) {
                aceptar(postulacion, oferta);
            } else if (postulacion.estado() == EstadoDePostulacion.ACEPTADA) {
                deshacerAceptacion(postulacion);
            }
            postulaciones.cambiarEstado(postulacionId, decision);
            return conPostulante(exigirPostulacion(postulacionId));
        });
        if (requiereEntrega) {
            bandeja.intentarEntregar();
        }
        return resultado;
    }

    private void aceptar(Postulacion postulacion, Oferta oferta) {
        if (oferta.estaCerrada() || postulaciones.tieneAceptada(oferta.id())) {
            throw new ErrorDeNegocio(CodigoDeError.OFERTA_CERRADA, "Ya elegiste a otra persona.");
        }
        if (chocaConHorarioAceptado(postulacion.estudianteId(), oferta.turno())
                || !horario.sigueCabiendo(postulacion.estudianteId(), oferta.id())) {
            // El horario del estudiante es privado: no se dice con qué choca.
            throw new ErrorDeNegocio(CodigoDeError.CHOCA_CON_HORARIO,
                    "Este estudiante ya no tiene libre ese horario.");
        }
        long trabajoId = trabajos.crear(postulacion.id());
        horariosAceptados.guardar(trabajoId, postulacion.estudianteId(), oferta.turno());
        bandeja.registrarAceptacion(
                oferta.id(), postulacion.estudianteId(), trabajoId, oferta.titulo(), oferta.turno());
    }

    private void deshacerAceptacion(Postulacion postulacion) {
        long trabajoId = trabajos.borrarSinEmpezar(postulacion.id())
                .orElseThrow(() -> cambioNoPermitido("El trabajo ya empezó."));
        horariosAceptados.borrar(trabajoId);
        bandeja.registrarDeshacer(postulacion.ofertaId(), trabajoId);
    }

    private boolean chocaConHorarioAceptado(long estudianteId, Turno turno) {
        Bloque nuevo = bloqueDe(turno);
        return horariosAceptados.bloquesDe(estudianteId).stream()
                .anyMatch(ocupado -> ocupado.chocaCon(nuevo));
    }

    private static Bloque bloqueDe(Turno turno) {
        return turno.esDeUnSoloDia()
                ? new Bloque(turno.fecha(), turno.desde(), turno.hasta())
                : new Bloque(Dia.valueOf(turno.dia()).deLaSemana(), turno.desde(), turno.hasta());
    }

    private PostulacionRecibida conPostulante(Postulacion postulacion) {
        long estudianteId = postulacion.estudianteId();
        DatosDelPostulante datos = participantes.buscarPostulante(estudianteId);
        return PostulacionRecibida.crear(postulacion, new Postulante(
                datos.id(), datos.nombre(), datos.carrera(), datos.semestre(), datos.fotoUrl(),
                datos.habilidades(), notas.notaDelEstudiante(estudianteId), historialDe(estudianteId)));
    }

    private List<Postulante.TrabajoTerminado> historialDe(long estudianteId) {
        Map<Long, BigDecimal> terminados = notas.notasPorOfertaTerminada(estudianteId);
        Map<Long, Oferta> susOfertas = ofertas.buscarOfertas(terminados.keySet());
        return terminados.entrySet().stream()
                .map(terminado -> new Postulante.TrabajoTerminado(
                        susOfertas.get(terminado.getKey()).titulo(), terminado.getValue()))
                .toList();
    }

    private Postulacion exigirPostulacion(long postulacionId) {
        return postulaciones.buscarPorId(postulacionId).orElseThrow(() -> new ErrorDeNegocio(
                CodigoDeError.NO_EXISTE, "No encontramos lo que buscas."));
    }

    private static void exigirQueSeaSuya(Oferta oferta, long empleadorId) {
        if (oferta.negocioId() != empleadorId) {
            throw new ErrorDeNegocio(CodigoDeError.SIN_PERMISO, "Esta acción no te corresponde.");
        }
    }

    private static ErrorDeNegocio cambioNoPermitido(String detalle) {
        return new ErrorDeNegocio(CodigoDeError.CAMBIO_NO_PERMITIDO, detalle);
    }
}
