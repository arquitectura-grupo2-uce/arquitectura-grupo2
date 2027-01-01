package ec.edu.uce.camello.clientes;

/** Utilidades para las URLs de los demas servicios. */
final class ErroresHttp {

    private ErroresHttp() {
    }

    static String sinBarraFinal(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
