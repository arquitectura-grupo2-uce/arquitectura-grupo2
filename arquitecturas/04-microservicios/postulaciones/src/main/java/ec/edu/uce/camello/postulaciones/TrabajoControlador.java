package ec.edu.uce.camello.postulaciones;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import ec.edu.uce.camello.cuentas.dominio.Rol;
import ec.edu.uce.camello.cuentas.seguridad.RequiereRol;
import ec.edu.uce.camello.cuentas.seguridad.SesionAutenticada;
import ec.edu.uce.camello.errores.CampoInvalido;
import ec.edu.uce.camello.errores.ErrorDeDatosInvalidos;
import jakarta.validation.Valid;

@RestController
public class TrabajoControlador {

    private final TrabajoServicio trabajos;
    private final CalificacionServicio calificaciones;

    public TrabajoControlador(TrabajoServicio trabajos, CalificacionServicio calificaciones) {
        this.trabajos = trabajos;
        this.calificaciones = calificaciones;
    }

    @GetMapping("/trabajos")
    public List<Trabajo> listarTrabajos(
            SesionAutenticada sesion, @RequestParam(required = false) EstadoDeTrabajo estado) {
        return trabajos.listarTrabajos(sesion, estado);
    }

    @PutMapping("/trabajos/{trabajoId}/estado")
    @RequiereRol(Rol.EMPLEADOR)
    public Trabajo avanzarTrabajo(
            SesionAutenticada sesion,
            @PathVariable long trabajoId,
            @Valid @RequestBody AvanceDeTrabajo avance) {
        if (avance.estado() == EstadoDeTrabajo.POR_EMPEZAR) {
            throw new ErrorDeDatosInvalidos(List.of(
                    new CampoInvalido("estado", "Elige EN_CURSO o TERMINADO")));
        }
        return trabajos.avanzarTrabajo(sesion, trabajoId, avance.estado());
    }

    @GetMapping("/trabajos/{trabajoId}/calificaciones")
    public List<PeriodoCalificado> verCalificacionesDelTrabajo(
            SesionAutenticada sesion, @PathVariable long trabajoId) {
        return calificaciones.verCalificacionesDelTrabajo(sesion, trabajoId);
    }

    @PostMapping("/trabajos/{trabajoId}/calificaciones")
    @ResponseStatus(HttpStatus.CREATED)
    public PeriodoCalificado calificar(
            SesionAutenticada sesion,
            @PathVariable long trabajoId,
            @Valid @RequestBody CalificacionNueva nueva) {
        return calificaciones.calificar(sesion, trabajoId, nueva);
    }

    @GetMapping("/calificaciones")
    public List<Calificacion> listarCalificacionesRecibidas(@RequestParam long cuentaId) {
        return calificaciones.listarRecibidas(cuentaId);
    }
}
