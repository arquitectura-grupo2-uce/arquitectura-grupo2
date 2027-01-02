package ec.edu.uce.camello.adaptador.entrada.heredado;

import org.springframework.stereotype.Component;

import ec.edu.uce.camello.aplicacion.postulaciones.puerto.entrada.ConsultarNotas;
import ec.edu.uce.camello.cuentas.HistorialDelNegocio;
import ec.edu.uce.camello.dominio.cuentas.NotaDelNegocio;

/**
 * Implementa el puerto que Cuentas usa para la nota visible y los estudiantes que trabajaron
 * en un negocio, delegando en el puerto de entrada ConsultarNotas.
 */
@Component
public class HistorialDelNegocioAdaptador implements HistorialDelNegocio {

    private final ConsultarNotas notas;

    public HistorialDelNegocioAdaptador(ConsultarNotas notas) {
        this.notas = notas;
    }

    @Override
    public NotaDelNegocio notaDelNegocio(long negocioId) {
        return notas.notaDelNegocio(negocioId);
    }

    @Override
    public int estudiantesQueTrabajaron(long negocioId) {
        return notas.estudiantesQueTrabajaron(negocioId);
    }
}
