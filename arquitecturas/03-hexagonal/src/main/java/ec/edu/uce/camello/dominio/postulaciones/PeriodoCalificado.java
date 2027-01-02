package ec.edu.uce.camello.dominio.postulaciones;

/** La nota del otro queda en null hasta que los dos califican. */
public record PeriodoCalificado(String periodo, Calificacion mia, Calificacion delOtro, boolean visible) {

    public static PeriodoCalificado crear(String periodo, Calificacion mia, Calificacion delOtro) {
        boolean visible = mia != null && delOtro != null;
        return new PeriodoCalificado(periodo, mia, visible ? delOtro : null, visible);
    }
}
