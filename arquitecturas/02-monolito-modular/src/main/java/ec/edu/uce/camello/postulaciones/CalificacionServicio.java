package ec.edu.uce.camello.postulaciones;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toList;

import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ec.edu.uce.camello.cuentas.CuentasApi;
import ec.edu.uce.camello.cuentas.DatosDelPostulante;
import ec.edu.uce.camello.cuentas.dominio.Rol;
import ec.edu.uce.camello.cuentas.seguridad.SesionAutenticada;
import ec.edu.uce.camello.errores.CampoInvalido;
import ec.edu.uce.camello.errores.CodigoDeError;
import ec.edu.uce.camello.errores.ErrorDeDatosInvalidos;
import ec.edu.uce.camello.errores.ErrorDeNegocio;
import ec.edu.uce.camello.errores.TextoInvalido;
import ec.edu.uce.camello.ofertas.Oferta;
import ec.edu.uce.camello.ofertas.OfertasApi;

@Service
class CalificacionServicio {

    private final CalificacionRepositorio calificaciones;
    private final TrabajoServicio trabajos;
    private final OfertasApi ofertas;
    private final CuentasApi cuentas;
    private final Clock reloj;

    public CalificacionServicio(
            CalificacionRepositorio calificaciones,
            TrabajoServicio trabajos,
            OfertasApi ofertas,
            CuentasApi cuentas,
            Clock reloj) {
        this.calificaciones = calificaciones;
        this.trabajos = trabajos;
        this.ofertas = ofertas;
        this.cuentas = cuentas;
        this.reloj = reloj;
    }

    @Transactional
    public PeriodoCalificado calificar(SesionAutenticada sesion, long trabajoId, CalificacionNueva nueva) {
        TrabajoGuardado trabajo = trabajos.buscarTrabajoDe(sesion, trabajoId);
        validarEtiquetas(nueva.etiquetas(), sesion.rol());
        if (TextoInvalido.contieneCaracterNulo(nueva.comentario())) {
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
        if (calificaciones.yaCalifico(trabajoId, sesion.rol(), periodo)) {
            throw yaCalificaste();
        }
        try {
            calificaciones.crear(trabajoId, sesion.rol(), periodo, nueva, ahora);
        } catch (DuplicateKeyException error) {
            throw yaCalificaste();
        }
        return periodosDe(trabajoId, sesion.rol()).stream()
                .filter(calificado -> calificado.periodo().equals(periodo))
                .findFirst()
                .orElseThrow();
    }

    public List<PeriodoCalificado> verCalificacionesDelTrabajo(SesionAutenticada sesion, long trabajoId) {
        trabajos.buscarTrabajoDe(sesion, trabajoId);
        return periodosDe(trabajoId, sesion.rol());
    }

    public List<Calificacion> listarRecibidas(long cuentaId) {
        List<CalificacionGuardada> recibidas = cuentas.buscarRol(cuentaId) == Rol.ESTUDIANTE
                ? calificaciones.visiblesDelEstudiante(cuentaId)
                : calificaciones.visiblesDeLasOfertas(ofertas.idsDelNegocio(cuentaId));
        Map<Long, Oferta> susOfertas = ofertas.buscarOfertas(
                recibidas.stream().map(CalificacionGuardada::ofertaId).toList());
        return recibidas.stream()
                .map(guardada -> mostrar(guardada, susOfertas.get(guardada.ofertaId())))
                .toList();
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
        DatosDelPostulante estudiante = cuentas.buscarPostulante(guardada.estudianteId());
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

    private static ErrorDeNegocio yaCalificaste() {
        return new ErrorDeNegocio(CodigoDeError.YA_CALIFICASTE, "Ya enviaste tu nota de este periodo.");
    }
}
