package ec.edu.uce.camello.emparejamiento;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import ec.edu.uce.camello.cuentas.seguridad.Publico;

/**
 * API interna para los otros servicios. No se publica en el gateway:
 * solo se llama dentro de la red de contenedores.
 */
@RestController
@Publico
public class EmparejamientoInternoControlador {

    private final EmparejamientoServicio emparejamiento;

    public EmparejamientoInternoControlador(EmparejamientoServicio emparejamiento) {
        this.emparejamiento = emparejamiento;
    }

    @GetMapping("/interno/emparejamiento/evaluaciones")
    public Evaluacion evaluar(@RequestParam long estudianteId, @RequestParam long ofertaId) {
        Recomendacion recomendacion = emparejamiento.verRecomendacion(estudianteId, ofertaId);
        return new Evaluacion(
                estudianteId,
                ofertaId,
                recomendacion.choca(),
                recomendacion.choque(),
                recomendacion.afinidad());
    }

    public record Evaluacion(
            long estudianteId, long ofertaId, boolean choca, Choque choque, Afinidad afinidad) {
    }
}
