package ec.edu.uce.camello.clientes;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import ec.edu.uce.camello.compartido.Evaluacion;
import ec.edu.uce.camello.errores.CodigoDeError;
import ec.edu.uce.camello.errores.ErrorDeNegocio;

/**
 * Cliente HTTP hacia Emparejamiento. Espera:
 * GET /v1/interno/emparejamiento/evaluaciones?estudianteId=..&ofertaId=..
 */
@Component
public class EmparejamientoRemotoHttp implements EmparejamientoRemoto {

    private static final String SERVICIO = "Emparejamiento";

    private final RestClient restClient;

    public EmparejamientoRemotoHttp(
            @Value("${camello.servicios.emparejamiento.url}") String url,
            @Value("${camello.servicios.tiempo-conexion-ms:1500}") long tiempoConexionMs,
            @Value("${camello.servicios.tiempo-lectura-ms:3000}") long tiempoLecturaMs) {
        SimpleClientHttpRequestFactory peticiones = new SimpleClientHttpRequestFactory();
        peticiones.setConnectTimeout(Duration.ofMillis(tiempoConexionMs));
        peticiones.setReadTimeout(Duration.ofMillis(tiempoLecturaMs));
        this.restClient = RestClient.builder()
                .baseUrl(ErroresHttp.sinBarraFinal(url))
                .requestFactory(peticiones)
                .build();
    }

    @Override
    public Evaluacion evaluar(long estudianteId, long ofertaId) {
        try {
            Evaluacion evaluacion = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/v1/interno/emparejamiento/evaluaciones")
                            .queryParam("estudianteId", estudianteId)
                            .queryParam("ofertaId", ofertaId)
                            .build())
                    .retrieve()
                    .body(Evaluacion.class);
            if (evaluacion == null) {
                throw noDisponible();
            }
            return evaluacion;
        } catch (RestClientResponseException error) {
            if (error.getStatusCode().value() == 404) {
                throw new ErrorDeNegocio(CodigoDeError.NO_EXISTE, "No encontramos lo que buscas.");
            }
            throw ErroresHttp.traducir(error, SERVICIO);
        } catch (RestClientException error) {
            throw noDisponible();
        }
    }

    private static ErrorDeNegocio noDisponible() {
        return ErroresHttp.noDisponible(SERVICIO);
    }
}
