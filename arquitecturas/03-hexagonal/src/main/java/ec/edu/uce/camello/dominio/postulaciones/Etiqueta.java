package ec.edu.uce.camello.dominio.postulaciones;

import ec.edu.uce.camello.dominio.cuentas.Rol;

public enum Etiqueta {
    RESPETO_MIS_CLASES(Rol.ESTUDIANTE),
    PAGO_A_TIEMPO(Rol.ESTUDIANTE),
    EXPLICO_BIEN(Rol.ESTUDIANTE),
    BUEN_AMBIENTE(Rol.ESTUDIANTE),
    FUE_PUNTUAL(Rol.EMPLEADOR),
    APRENDE_RAPIDO(Rol.EMPLEADOR),
    RESUELVE_SOLO(Rol.EMPLEADOR),
    TRATA_BIEN(Rol.EMPLEADOR);

    private final Rol autor;

    Etiqueta(Rol autor) {
        this.autor = autor;
    }

    public boolean laUsa(Rol rol) {
        return autor == rol;
    }
}
