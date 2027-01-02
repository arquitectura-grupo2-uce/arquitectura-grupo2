package ec.edu.uce.camello.dominio.postulaciones;

public enum EstadoDeTrabajo {
    POR_EMPEZAR,
    EN_CURSO,
    TERMINADO;

    /** Solo avanza. Uno de un solo día pasa directo de POR_EMPEZAR a TERMINADO. */
    public boolean puedePasarA(EstadoDeTrabajo siguiente, boolean esDeUnSoloDia) {
        return switch (this) {
            case POR_EMPEZAR -> siguiente == (esDeUnSoloDia ? TERMINADO : EN_CURSO);
            case EN_CURSO -> siguiente == TERMINADO;
            case TERMINADO -> false;
        };
    }
}
