package ec.edu.uce.camello.cuentas;

/**
 * Puerto que Cuentas usa para conocer la nota visible de un estudiante.
 * Lo implementa Postulaciones para que Cuentas no lea las tablas de calificaciones.
 */
public interface NotasDeEstudiantes {

    Nota notaDelEstudiante(long estudianteId);
}
