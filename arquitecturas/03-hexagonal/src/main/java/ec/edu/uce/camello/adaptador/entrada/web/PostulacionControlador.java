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

import ec.edu.uce.camello.aplicacion.postulaciones.puerto.entrada.ConsultarPostulaciones;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.entrada.DecidirPostulacion;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.entrada.Postular;
import ec.edu.uce.camello.cuentas.seguridad.RequiereRol;
import ec.edu.uce.camello.cuentas.seguridad.SesionAutenticada;
import ec.edu.uce.camello.dominio.cuentas.Rol;
import ec.edu.uce.camello.dominio.postulaciones.EstadoDePostulacion;
import ec.edu.uce.camello.dominio.postulaciones.PostulacionEnviada;
import ec.edu.uce.camello.dominio.postulaciones.PostulacionRecibida;
import jakarta.validation.Valid;

@RestController
public class PostulacionControlador {

    private final Postular postular;
    private final ConsultarPostulaciones consultarPostulaciones;
    private final DecidirPostulacion decidirPostulacion;

    public PostulacionControlador(
            Postular postular,
            ConsultarPostulaciones consultarPostulaciones,
            DecidirPostulacion decidirPostulacion) {
        this.postular = postular;
        this.consultarPostulaciones = consultarPostulaciones;
        this.decidirPostulacion = decidirPostulacion;
    }

    @PostMapping("/postulaciones")
    @ResponseStatus(HttpStatus.CREATED)
    @RequiereRol(Rol.ESTUDIANTE)
    public PostulacionEnviada postular(
            SesionAutenticada sesion, @Valid @RequestBody PostulacionNueva nueva) {
        return postular.postular(sesion.cuentaId(), nueva.ofertaId());
    }

    @GetMapping("/postulaciones/enviadas")
    @RequiereRol(Rol.ESTUDIANTE)
    public List<PostulacionEnviada> listarPostulacionesEnviadas(
            SesionAutenticada sesion, @RequestParam(required = false) EstadoDePostulacion estado) {
        return consultarPostulaciones.listarEnviadas(sesion.cuentaId(), estado);
    }

    @GetMapping("/postulaciones/recibidas")
    @RequiereRol(Rol.EMPLEADOR)
    public List<PostulacionRecibida> listarPostulacionesRecibidas(
            SesionAutenticada sesion, @RequestParam long ofertaId) {
        return consultarPostulaciones.listarRecibidas(sesion.cuentaId(), ofertaId);
    }

    @PutMapping("/postulaciones/{postulacionId}/estado")
    @RequiereRol(Rol.EMPLEADOR)
    public PostulacionRecibida decidirPostulacion(
            SesionAutenticada sesion,
            @PathVariable long postulacionId,
            @Valid @RequestBody Decision decision) {
        return decidirPostulacion.decidir(sesion.cuentaId(), postulacionId, decision.estado());
    }
}
