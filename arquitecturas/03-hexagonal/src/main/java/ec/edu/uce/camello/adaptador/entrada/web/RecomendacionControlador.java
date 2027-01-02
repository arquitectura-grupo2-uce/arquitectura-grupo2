package ec.edu.uce.camello.adaptador.entrada.web;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.entrada.ConsultarRecomendaciones;
import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.entrada.GuardarOfertas;
import ec.edu.uce.camello.cuentas.seguridad.RequiereRol;
import ec.edu.uce.camello.cuentas.seguridad.SesionAutenticada;
import ec.edu.uce.camello.dominio.cuentas.Rol;
import ec.edu.uce.camello.dominio.emparejamiento.FiltroDeRecomendaciones;
import ec.edu.uce.camello.dominio.emparejamiento.PaginaDeRecomendaciones;
import ec.edu.uce.camello.dominio.emparejamiento.Recomendacion;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

@RestController
@RequiereRol(Rol.ESTUDIANTE)
public class RecomendacionControlador {

    private final ConsultarRecomendaciones recomendaciones;
    private final GuardarOfertas guardados;

    public RecomendacionControlador(
            ConsultarRecomendaciones recomendaciones,
            GuardarOfertas guardados) {
        this.recomendaciones = recomendaciones;
        this.guardados = guardados;
    }

    @GetMapping("/recomendaciones")
    public PaginaDeRecomendaciones listarRecomendaciones(
            SesionAutenticada sesion,
            @RequestParam(required = false)
            @Size(max = 80, message = "Escribe hasta 80 letras") String texto,
            @RequestParam(defaultValue = "false") boolean soloCaben,
            @RequestParam(defaultValue = "false") boolean deMiCarrera,
            @RequestParam(defaultValue = "false") boolean soloGuardadas,
            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "Empieza en 0") int pagina,
            @RequestParam(defaultValue = "20")
            @Min(value = 1, message = "Debe estar entre 1 y 50")
            @Max(value = 50, message = "Debe estar entre 1 y 50") int tamano) {
        FiltroDeRecomendaciones filtro = new FiltroDeRecomendaciones(
                texto, soloCaben, deMiCarrera, soloGuardadas);
        return recomendaciones.listar(sesion.cuentaId(), filtro, pagina, tamano);
    }

    @GetMapping("/recomendaciones/{ofertaId}")
    public Recomendacion verRecomendacion(SesionAutenticada sesion, @PathVariable long ofertaId) {
        return recomendaciones.ver(sesion.cuentaId(), ofertaId);
    }

    @PutMapping("/guardados/{ofertaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void guardarOferta(SesionAutenticada sesion, @PathVariable long ofertaId) {
        guardados.guardar(sesion.cuentaId(), ofertaId);
    }

    @DeleteMapping("/guardados/{ofertaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void quitarGuardada(SesionAutenticada sesion, @PathVariable long ofertaId) {
        guardados.quitar(sesion.cuentaId(), ofertaId);
    }
}
