package ec.edu.uce.camello.cuentas;

/**
 * Puerto que Cuentas usa para conocer la nota visible y los estudiantes que trabajaron en un negocio.
 * Lo implementa Postulaciones para que Cuentas no lea las tablas de trabajos ni calificaciones.
 */
public interface HistorialDelNegocio {

    NotaDelNegocio notaDelNegocio(long negocioId);

    int estudiantesQueTrabajaron(long negocioId);
}
