package ec.edu.uce.camello.postulaciones;

public enum EstadoDePostulacion {
    ENVIADA,
    ACEPTADA,
    RECHAZADA;

    /** Se decide desde ENVIADA, y cualquier decisión solo puede volver a ENVIADA. */
    public boolean puedePasarA(EstadoDePostulacion siguiente) {
        return this != siguiente && (this == ENVIADA || siguiente == ENVIADA);
    }
}
