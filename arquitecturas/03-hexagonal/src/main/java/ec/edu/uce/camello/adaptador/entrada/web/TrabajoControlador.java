package ec.edu.uce.camello.adaptador.entrada.web;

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

import ec.edu.uce.camello.aplicacion.postulaciones.puerto.entrada.Calificar;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.entrada.ConsultarNotas;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.entrada.GestionarTrabajos;
import ec.edu.uce.camello.cuentas.seguridad.RequiereRol;
import ec.edu.uce.camello.cuentas.seguridad.SesionAutenticada;
import ec.edu.uce.camello.dominio.cuentas.Rol;
import ec.edu.uce.camello.dominio.errores.CampoInvalido;
import ec.edu.uce.camello.dominio.errores.ErrorDeDatosInvalidos;
import ec.edu.uce.camello.dominio.postulaciones.Calificacion;
import ec.edu.uce.camello.dominio.postulaciones.EstadoDeTrabajo;
import ec.edu.uce.camello.dominio.postulaciones.PeriodoCalificado;
import ec.edu.uce.camello.dominio.postulaciones.Trabajo;
import jakarta.validation.Valid;

@RestController
public class TrabajoControlador {

    private final GestionarTrabajos trabajos;
    private final Calificar calificar;
    private final ConsultarNotas notas;

    public TrabajoControlador(
            GestionarTrabajos trabajos,
            Calificar calificar,
            ConsultarNotas notas) {
        this.trabajos = trabajos;
        this.calificar = calificar;
        this.notas = notas;
    }

    @GetMapping("/trabajos")
    public List<Trabajo> listarTrabajos(
            SesionAutenticada sesion, @RequestParam(required = false) EstadoDeTrabajo estado) {
        return trabajos.listarTrabajos(sesion.cuentaId(), sesion.rol(), estado);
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
        return trabajos.avanzarTrabajo(sesion.cuentaId(), sesion.rol(), trabajoId, avance.estado());
    }

    @GetMapping("/trabajos/{trabajoId}/calificaciones")
    public List<PeriodoCalificado> verCalificacionesDelTrabajo(
            SesionAutenticada sesion, @PathVariable long trabajoId) {
        return notas.verCalificacionesDelTrabajo(sesion.cuentaId(), sesion.rol(), trabajoId);
    }

    @PostMapping("/trabajos/{trabajoId}/calificaciones")
    @ResponseStatus(HttpStatus.CREATED)
    public PeriodoCalificado calificar(
            SesionAutenticada sesion,
            @PathVariable long trabajoId,
            @Valid @RequestBody CalificacionNueva nueva) {
        return calificar.calificar(
                sesion.cuentaId(), sesion.rol(), trabajoId,
                nueva.nota(), nueva.etiquetas(), nueva.comentario());
    }

    @GetMapping("/calificaciones")
    public List<Calificacion> listarCalificacionesRecibidas(@RequestParam long cuentaId) {
        return notas.listarRecibidas(cuentaId);
    }
}
