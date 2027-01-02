package ec.edu.uce.camello.clientes;

import ec.edu.uce.camello.errores.CodigoDeError;
import ec.edu.uce.camello.errores.ErrorDeNegocio;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Convierte una respuesta de error de otro servicio en un error de negocio.
 * Si el otro servicio respondió con un ProblemDetail con codigo (por ejemplo
 * PERFIL_INCOMPLETO), se conserva; si no, se informa que el servicio no está disponible.
 */
final class ErroresHttp {

    private static final JsonMapper json = JsonMapper.builder().build();

    private ErroresHttp() {
    }

    static ErrorDeNegocio noDisponible(String servicio) {
        return new ErrorDeNegocio(
                CodigoDeError.SERVICIO_NO_DISPONIBLE,
                "El servicio de " + servicio + " no está disponible. Intenta de nuevo más tarde.");
    }

    static ErrorDeNegocio traducir(RestClientResponseException error, String servicio) {
        int estado = error.getStatusCode().value();
        if (estado >= 400 && estado < 500 && estado != 404) {
            try {
                JsonNode cuerpo = json.readTree(error.getResponseBodyAsString());
                String codigo = cuerpo.path("codigo").asString(null);
                String detalle = cuerpo.path("detail").asString(null);
                if (codigo != null) {
                    CodigoDeError conocido = CodigoDeError.valueOf(codigo);
                    return new ErrorDeNegocio(
                            conocido, detalle == null ? conocido.titulo() : detalle);
                }
            } catch (RuntimeException cuerpoIlegible) {
                // Se responde como servicio no disponible.
            }
        }
        return noDisponible(servicio);
    }

    static String sinBarraFinal(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
