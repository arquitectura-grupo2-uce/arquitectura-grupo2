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
import jakarta.validation.Valid;

@RestController
public class PostulacionControlador {

    private final PostulacionServicio postulaciones;

    public PostulacionControlador(PostulacionServicio postulaciones) {
        this.postulaciones = postulaciones;
    }

    @PostMapping("/postulaciones")
    @ResponseStatus(HttpStatus.CREATED)
    @RequiereRol(Rol.ESTUDIANTE)
    public PostulacionEnviada postular(
            SesionAutenticada sesion, @Valid @RequestBody PostulacionNueva nueva) {
        return postulaciones.postular(sesion.cuentaId(), nueva.ofertaId());
    }

    @GetMapping("/postulaciones/enviadas")
    @RequiereRol(Rol.ESTUDIANTE)
    public List<PostulacionEnviada> listarPostulacionesEnviadas(
            SesionAutenticada sesion, @RequestParam(required = false) EstadoDePostulacion estado) {
        return postulaciones.listarEnviadas(sesion.cuentaId(), estado);
    }

    @GetMapping("/postulaciones/recibidas")
    @RequiereRol(Rol.EMPLEADOR)
    public List<PostulacionRecibida> listarPostulacionesRecibidas(
            SesionAutenticada sesion, @RequestParam long ofertaId) {
        return postulaciones.listarRecibidas(sesion.cuentaId(), ofertaId);
    }

    @PutMapping("/postulaciones/{postulacionId}/estado")
    @RequiereRol(Rol.EMPLEADOR)
    public PostulacionRecibida decidirPostulacion(
            SesionAutenticada sesion,
            @PathVariable long postulacionId,
            @Valid @RequestBody Decision decision) {
        return postulaciones.decidir(sesion.cuentaId(), postulacionId, decision.estado());
    }
}
