package ec.edu.uce.camello.adaptador.entrada.heredado;

import org.springframework.stereotype.Component;

import ec.edu.uce.camello.aplicacion.postulaciones.puerto.entrada.ConsultarNotas;
import ec.edu.uce.camello.cuentas.NotasDeEstudiantes;
import ec.edu.uce.camello.dominio.cuentas.Nota;

/**
 * Implementa el puerto que Cuentas usa para la nota visible de un estudiante,
 * delegando en el puerto de entrada ConsultarNotas.
 */
@Component
public class NotasDeEstudiantesAdaptador implements NotasDeEstudiantes {

    private final ConsultarNotas notas;

    public NotasDeEstudiantesAdaptador(ConsultarNotas notas) {
        this.notas = notas;
    }

    @Override
    public Nota notaDelEstudiante(long estudianteId) {
        return notas.notaDelEstudiante(estudianteId);
    }
}
