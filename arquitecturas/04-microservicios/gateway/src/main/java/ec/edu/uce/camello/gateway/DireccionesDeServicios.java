package ec.edu.uce.camello.gateway;

import java.net.URI;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("camello")
public record DireccionesDeServicios(
        Map<Servicio, URI> servicios, long tiempoConexionMs, long tiempoRespuestaMs) {

    public URI de(Servicio servicio) {
        return servicios.get(servicio);
    }
}
