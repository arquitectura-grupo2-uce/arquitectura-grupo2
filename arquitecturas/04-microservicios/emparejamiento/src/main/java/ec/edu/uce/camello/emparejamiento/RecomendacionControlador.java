package ec.edu.uce.camello.emparejamiento;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import ec.edu.uce.camello.cuentas.dominio.Rol;
import ec.edu.uce.camello.cuentas.seguridad.RequiereRol;
import ec.edu.uce.camello.cuentas.seguridad.SesionAutenticada;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

@RestController
@RequiereRol(Rol.ESTUDIANTE)
public class RecomendacionControlador {

    private final EmparejamientoServicio emparejamiento;

    public RecomendacionControlador(EmparejamientoServicio emparejamiento) {
        this.emparejamiento = emparejamiento;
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
        return emparejamiento.listarRecomendaciones(sesion.cuentaId(), filtro, pagina, tamano);
    }

    @GetMapping("/recomendaciones/{ofertaId}")
    public Recomendacion verRecomendacion(SesionAutenticada sesion, @PathVariable long ofertaId) {
        return emparejamiento.verRecomendacion(sesion.cuentaId(), ofertaId);
    }

    @PutMapping("/guardados/{ofertaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void guardarOferta(SesionAutenticada sesion, @PathVariable long ofertaId) {
        emparejamiento.guardarOferta(sesion.cuentaId(), ofertaId);
    }

    @DeleteMapping("/guardados/{ofertaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void quitarGuardada(SesionAutenticada sesion, @PathVariable long ofertaId) {
        emparejamiento.quitarGuardada(sesion.cuentaId(), ofertaId);
    }
}
