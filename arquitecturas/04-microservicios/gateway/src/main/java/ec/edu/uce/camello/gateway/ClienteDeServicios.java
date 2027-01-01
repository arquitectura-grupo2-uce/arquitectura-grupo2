package ec.edu.uce.camello.gateway;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Repite la petición en el servicio que corresponde y trae su respuesta tal como llegó. */
@Component
public class ClienteDeServicios {

    private static final Logger registro = LoggerFactory.getLogger(ClienteDeServicios.class);

    private final DireccionesDeServicios direcciones;
    private final HttpClient http;

    public ClienteDeServicios(DireccionesDeServicios direcciones) {
        this.direcciones = direcciones;
        this.http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(Duration.ofMillis(direcciones.tiempoConexionMs()))
                .build();
    }

    /** Está vacío si el servicio está apagado o tardó demasiado. */
    public Optional<HttpResponse<byte[]>> enviar(
            Servicio servicio, String metodo, String rutaConConsulta, Map<String, String> cabeceras, byte[] cuerpo) {
        HttpRequest.Builder peticion = HttpRequest.newBuilder(
                        URI.create(direcciones.de(servicio) + rutaConConsulta))
                .timeout(Duration.ofMillis(direcciones.tiempoRespuestaMs()))
                .method(metodo, cuerpo.length == 0
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofByteArray(cuerpo));
        cabeceras.forEach(peticion::header);
        try {
            return Optional.of(http.send(peticion.build(), HttpResponse.BodyHandlers.ofByteArray()));
        } catch (IOException error) {
            registro.warn("{} no responde: {}", servicio, error.toString());
            return Optional.empty();
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        }
    }
}
