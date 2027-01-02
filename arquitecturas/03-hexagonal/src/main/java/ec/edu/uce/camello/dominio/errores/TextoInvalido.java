package ec.edu.uce.camello.dominio.errores;

/** Detecta textos con caracteres que la base de datos no admite, como el carácter nulo. */
public final class TextoInvalido {

    public static final String MENSAJE = "El texto contiene un carácter no permitido.";

    private TextoInvalido() {
    }

    public static boolean contieneCaracterNulo(String texto) {
        return texto != null && texto.indexOf('\0') >= 0;
    }
}
