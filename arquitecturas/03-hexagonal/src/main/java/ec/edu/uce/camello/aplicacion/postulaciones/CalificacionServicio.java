package ec.edu.uce.camello.aplicacion.postulaciones;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toList;

import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import ec.edu.uce.camello.aplicacion.postulaciones.puerto.entrada.Calificar;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.entrada.ConsultarNotas;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.CalificacionRepositorio;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.ConsultaDeParticipantes;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.GestionDeOfertas;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.NotaRepositorio;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.TrabajoRepositorio;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.Transaccion;
import ec.edu.uce.camello.dominio.cuentas.DatosDelPostulante;
import ec.edu.uce.camello.dominio.cuentas.Nota;
import ec.edu.uce.camello.dominio.cuentas.NotaDelNegocio;
import ec.edu.uce.camello.dominio.cuentas.Rol;
import ec.edu.uce.camello.dominio.errores.CampoInvalido;
import ec.edu.uce.camello.dominio.errores.CodigoDeError;
import ec.edu.uce.camello.dominio.errores.ErrorDeDatosInvalidos;
import ec.edu.uce.camello.dominio.errores.ErrorDeNegocio;
import ec.edu.uce.camello.dominio.errores.TextoInvalido;
import ec.edu.uce.camello.dominio.ofertas.Oferta;
import ec.edu.uce.camello.dominio.postulaciones.Calificacion;
import ec.edu.uce.camello.dominio.postulaciones.CalificacionGuardada;
import ec.edu.uce.camello.dominio.postulaciones.Etiqueta;
import ec.edu.uce.camello.dominio.postulaciones.PeriodoCalificado;
import ec.edu.uce.camello.dominio.postulaciones.PeriodoDeCalificacion;
import ec.edu.uce.camello.dominio.postulaciones.TrabajoGuardado;

public class CalificacionServicio implements Calificar, ConsultarNotas {

    private final CalificacionRepositorio calificaciones;
    private final TrabajoRepositorio trabajos;
    private final NotaRepositorio notas;
    private final GestionDeOfertas ofertas;
    private final ConsultaDeParticipantes participantes;
    private final Transaccion transacciones;
    private final Clock reloj;

    public CalificacionServicio(
            CalificacionRepositorio calificaciones,
            TrabajoRepositorio trabajos,
            NotaRepositorio notas,
            GestionDeOfertas ofertas,
            ConsultaDeParticipantes participantes,
            Transaccion transacciones,
            Clock reloj) {
        this.calificaciones = calificaciones;
        this.trabajos = trabajos;
        this.notas = notas;
        this.ofertas = ofertas;
        this.participantes = participantes;
        this.transacciones = transacciones;
        this.reloj = reloj;
    }

    @Override
    public PeriodoCalificado calificar(
            long cuentaId, Rol rol, long trabajoId, int nota, List<Etiqueta> etiquetas, String comentario) {
        List<Etiqueta> etiquetasLimpias = etiquetas == null ? List.of() : etiquetas;
        String comentarioLimpio = comentario == null || comentario.isBlank() ? null : comentario.strip();
        return transacciones.ejecutar(() -> {
            TrabajoGuardado trabajo = buscarTrabajoDe(cuentaId, rol, trabajoId);
            validarEtiquetas(etiquetasLimpias, rol);
            if (TextoInvalido.contieneCaracterNulo(comentarioLimpio)) {
                throw new ErrorDeDatosInvalidos(List.of(
                        new CampoInvalido("comentario", TextoInvalido.MENSAJE)));
            }
            Instant ahora = reloj.instant();
            Oferta oferta = ofertas.buscarOferta(trabajo.ofertaId());
            String periodo = PeriodoDeCalificacion.actual(trabajo, oferta.turno(), ahora)
                    .orElseThrow(() -> new ErrorDeNegocio(CodigoDeError.TRABAJO_SIN_EMPEZAR,
                            oferta.turno().esDeUnSoloDia()
                                    ? "Podrás calificar cuando termine."
                                    : "Podrás calificar cuando empiece."))
                    .toString();
            if (calificaciones.yaCalifico(trabajoId, rol, periodo)) {
                throw new ErrorDeNegocio(
                        CodigoDeError.YA_CALIFICASTE, "Ya enviaste tu nota de este periodo.");
            }
            calificaciones.crear(trabajoId, rol, periodo, nota, etiquetasLimpias, comentarioLimpio, ahora);
            return periodosDe(trabajoId, rol).stream()
                    .filter(calificado -> calificado.periodo().equals(periodo))
                    .findFirst()
                    .orElseThrow();
        });
    }

    @Override
    public List<PeriodoCalificado> verCalificacionesDelTrabajo(long cuentaId, Rol rol, long trabajoId) {
        buscarTrabajoDe(cuentaId, rol, trabajoId);
        return periodosDe(trabajoId, rol);
    }

    @Override
    public List<Calificacion> listarRecibidas(long cuentaId) {
        List<CalificacionGuardada> recibidas = participantes.buscarRol(cuentaId) == Rol.ESTUDIANTE
                ? calificaciones.visiblesDelEstudiante(cuentaId)
                : calificaciones.visiblesDeLasOfertas(ofertas.idsDelNegocio(cuentaId));
        Map<Long, Oferta> susOfertas = ofertas.buscarOfertas(
                recibidas.stream().map(CalificacionGuardada::ofertaId).toList());
        return recibidas.stream()
                .map(guardada -> mostrar(guardada, susOfertas.get(guardada.ofertaId())))
                .toList();
    }

    @Override
    public Nota notaDelEstudiante(long estudianteId) {
        return notas.notaDelEstudiante(estudianteId);
    }

    @Override
    public NotaDelNegocio notaDelNegocio(long negocioId) {
        return notas.notaDelNegocio(ofertas.idsDelNegocio(negocioId));
    }

    @Override
    public int estudiantesQueTrabajaron(long negocioId) {
        return notas.estudiantesQueTrabajaron(ofertas.idsDelNegocio(negocioId));
    }

    private TrabajoGuardado buscarTrabajoDe(long cuentaId, Rol rol, long trabajoId) {
        TrabajoGuardado trabajo = trabajos.buscarPorId(trabajoId).orElseThrow(() -> new ErrorDeNegocio(
                CodigoDeError.NO_EXISTE, "No encontramos lo que buscas."));
        long participante = rol == Rol.ESTUDIANTE
                ? trabajo.estudianteId()
                : ofertas.buscarOferta(trabajo.ofertaId()).negocioId();
        if (participante != cuentaId) {
            throw new ErrorDeNegocio(CodigoDeError.SIN_PERMISO, "Esta acción no te corresponde.");
        }
        return trabajo;
    }

    /** Solo salen los periodos que ya califiqué, para no avisar que el otro calificó primero. */
    private List<PeriodoCalificado> periodosDe(long trabajoId, Rol miRol) {
        Map<String, List<CalificacionGuardada>> porPeriodo = calificaciones.delTrabajo(trabajoId).stream()
                .collect(groupingBy(CalificacionGuardada::periodo, LinkedHashMap::new, toList()));
        return porPeriodo.entrySet().stream()
                .map(periodo -> PeriodoCalificado.crear(
                        periodo.getKey(),
                        buscarNota(periodo.getValue(), miRol, true),
                        buscarNota(periodo.getValue(), miRol, false)))
                .filter(periodo -> periodo.mia() != null)
                .toList();
    }

    private Calificacion buscarNota(List<CalificacionGuardada> delPeriodo, Rol miRol, boolean esMia) {
        return delPeriodo.stream()
                .filter(guardada -> (guardada.autor() == miRol) == esMia)
                .findFirst()
                .map(guardada -> mostrar(guardada, ofertas.buscarOferta(guardada.ofertaId())))
                .orElse(null);
    }

    private Calificacion mostrar(CalificacionGuardada guardada, Oferta oferta) {
        return new Calificacion(
                guardada.nota(), guardada.etiquetas(), guardada.comentario(),
                nombreDelAutor(guardada, oferta), oferta.titulo(), guardada.enviadaEn());
    }

    private String nombreDelAutor(CalificacionGuardada guardada, Oferta oferta) {
        if (guardada.autor() == Rol.EMPLEADOR) {
            return oferta.nombreNegocio();
        }
        DatosDelPostulante estudiante = participantes.buscarPostulante(guardada.estudianteId());
        return estudiante.nombre() + ", " + estudiante.carrera();
    }

    private static void validarEtiquetas(List<Etiqueta> etiquetas, Rol rol) {
        if (!etiquetas.stream().allMatch(etiqueta -> etiqueta.laUsa(rol))) {
            throw etiquetasInvalidas("Hay una etiqueta que no corresponde a tu cuenta");
        }
        if (new HashSet<>(etiquetas).size() != etiquetas.size()) {
            throw etiquetasInvalidas("Hay una etiqueta repetida");
        }
    }

    private static ErrorDeDatosInvalidos etiquetasInvalidas(String mensaje) {
        return new ErrorDeDatosInvalidos(List.of(new CampoInvalido("etiquetas", mensaje)));
    }
}
