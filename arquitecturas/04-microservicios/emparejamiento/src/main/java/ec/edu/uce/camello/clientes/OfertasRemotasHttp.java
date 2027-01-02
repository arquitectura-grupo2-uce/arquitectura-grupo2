package ec.edu.uce.camello.clientes;

import java.time.Duration;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import ec.edu.uce.camello.errores.CodigoDeError;
import ec.edu.uce.camello.errores.ErrorDeNegocio;
import ec.edu.uce.camello.ofertas.Oferta;

@Component
public class OfertasRemotasHttp implements OfertasRemotas {

    private final RestClient restClient;

    public OfertasRemotasHttp(
            @Value("${camello.servicios.ofertas.url}") String url,
            @Value("${camello.servicios.tiempo-conexion-ms:1500}") long tiempoConexionMs,
            @Value("${camello.servicios.tiempo-lectura-ms:3000}") long tiempoLecturaMs) {
        SimpleClientHttpRequestFactory peticiones = new SimpleClientHttpRequestFactory();
        peticiones.setConnectTimeout(Duration.ofMillis(tiempoConexionMs));
        peticiones.setReadTimeout(Duration.ofMillis(tiempoLecturaMs));
        this.restClient = RestClient.builder()
                .baseUrl(CuentasRemotasHttp.sinBarraFinal(url))
                .requestFactory(peticiones)
                .build();
    }

    @Override
    public List<Oferta> buscarPublicadas() {
        try {
            List<Oferta> ofertas = restClient.get()
                    .uri("/v1/interno/ofertas/publicadas")
                    .retrieve()
                    .body(new ParameterizedTypeReference<List<Oferta>>() {
                    });
            return ofertas == null ? List.of() : ofertas;
        } catch (RestClientResponseException error) {
            throw noDisponible();
        } catch (RestClientException error) {
            throw noDisponible();
        }
    }

    @Override
    public Oferta buscarOferta(long ofertaId) {
        try {
            Oferta oferta = restClient.get()
                    .uri("/v1/interno/ofertas/{id}", ofertaId)
                    .retrieve()
                    .body(Oferta.class);
            if (oferta == null) {
                throw noExiste();
            }
            return oferta;
        } catch (RestClientResponseException error) {
            if (error.getStatusCode().value() == 404) {
                throw noExiste();
            }
            throw noDisponible();
        } catch (RestClientException error) {
            throw noDisponible();
        }
    }

    private static ErrorDeNegocio noExiste() {
        return new ErrorDeNegocio(CodigoDeError.NO_EXISTE, "No encontramos lo que buscas.");
    }

    private static ErrorDeNegocio noDisponible() {
        return new ErrorDeNegocio(
                CodigoDeError.SERVICIO_NO_DISPONIBLE,
                "El servicio de Ofertas no está disponible. Intenta de nuevo más tarde.");
    }
}
