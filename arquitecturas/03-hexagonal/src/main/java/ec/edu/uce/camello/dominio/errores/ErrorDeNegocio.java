package ec.edu.uce.camello.dominio.errores;

public class ErrorDeNegocio extends RuntimeException {

    private final CodigoDeError codigo;

    public ErrorDeNegocio(CodigoDeError codigo, String detalle) {
        super(detalle);
        this.codigo = codigo;
    }

    public CodigoDeError codigo() {
        return codigo;
    }
}
