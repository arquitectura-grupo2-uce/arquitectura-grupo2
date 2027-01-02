package ec.edu.uce.camello.cuentas;

import ec.edu.uce.camello.dominio.cuentas.Nota;

/**
 * Puerto que Cuentas usa para conocer la nota visible de un estudiante.
 * Lo implementa Postulaciones para que Cuentas no lea las tablas de calificaciones.
 */
public interface NotasDeEstudiantes {

    Nota notaDelEstudiante(long estudianteId);
}
