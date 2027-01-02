package ec.edu.uce.camello.postulaciones;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import ec.edu.uce.camello.clientes.OfertasRemotas;
import ec.edu.uce.camello.cuentas.Nota;
import ec.edu.uce.camello.cuentas.NotaDelNegocio;
import ec.edu.uce.camello.cuentas.seguridad.Publico;

/**
 * API interna que Cuentas consulta para mostrar la nota visible de un estudiante
 * o negocio y cuántos estudiantes trabajaron con un negocio.
 */
@RestController
@Publico
public class PostulacionesInternoControlador {

    private final NotaRepositorio notas;
    private final OfertasRemotas ofertas;

    public PostulacionesInternoControlador(NotaRepositorio notas, OfertasRemotas ofertas) {
        this.notas = notas;
        this.ofertas = ofertas;
    }

    @GetMapping("/interno/notas/estudiantes/{estudianteId}")
    public Nota notaDelEstudiante(@PathVariable long estudianteId) {
        return notas.notaDelEstudiante(estudianteId);
    }

    @GetMapping("/interno/notas/negocios/{negocioId}")
    public NotaDelNegocio notaDelNegocio(@PathVariable long negocioId) {
        return notas.notaDelNegocio(ofertas.idsDelNegocio(negocioId));
    }

    @GetMapping("/interno/negocios/{negocioId}/estudiantes-que-trabajaron")
    public EstudiantesQueTrabajaron estudiantesQueTrabajaron(@PathVariable long negocioId) {
        return new EstudiantesQueTrabajaron(
                notas.estudiantesQueTrabajaron(ofertas.idsDelNegocio(negocioId)));
    }

    public record EstudiantesQueTrabajaron(int cantidad) {
    }
}
