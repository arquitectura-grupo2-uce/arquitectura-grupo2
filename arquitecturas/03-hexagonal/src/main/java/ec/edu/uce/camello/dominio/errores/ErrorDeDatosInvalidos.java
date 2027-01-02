package ec.edu.uce.camello.dominio.errores;

import java.util.List;

/** Error de datos inválidos que además indica qué campos revisar. */
public class ErrorDeDatosInvalidos extends ErrorDeNegocio {

    private final List<CampoInvalido> campos;

    public ErrorDeDatosInvalidos(List<CampoInvalido> campos) {
        super(CodigoDeError.DATOS_INVALIDOS, "Revisa los campos marcados.");
        this.campos = List.copyOf(campos);
    }

    public List<CampoInvalido> campos() {
        return campos;
    }
}
