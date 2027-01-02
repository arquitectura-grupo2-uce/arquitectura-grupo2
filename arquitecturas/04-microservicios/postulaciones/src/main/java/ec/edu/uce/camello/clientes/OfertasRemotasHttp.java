package ec.edu.uce.camello.clientes;

import java.time.Duration;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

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

/**
 * Cliente HTTP hacia Ofertas. Espera los endpoints internos acordados:
 * GET /v1/interno/ofertas/{id}, GET /v1/interno/ofertas?ids=1,2,3 y
 * GET /v1/interno/negocios/{negocioId}/ofertas/ids.
 */
@Component
public class OfertasRemotasHttp implements OfertasRemotas {

    private static final String SERVICIO = "Ofertas";

    private final RestClient restClient;

    public OfertasRemotasHttp(
            @Value("${camello.servicios.ofertas.url}") String url,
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
            throw ErroresHttp.traducir(error, SERVICIO);
        } catch (RestClientException error) {
            throw ErroresHttp.noDisponible(SERVICIO);
        }
    }

    @Override
    public Map<Long, Oferta> buscarOfertas(Collection<Long> ofertaIds) {
        if (ofertaIds.isEmpty()) {
            return Map.of();
        }
        String ids = ofertaIds.stream().distinct().map(String::valueOf).collect(Collectors.joining(","));
        try {
            List<Oferta> ofertas = restClient.get()
                    .uri(uriBuilder -> uriBuilder.path("/v1/interno/ofertas")
                            .queryParam("ids", ids)
                            .build())
                    .retrieve()
                    .body(new ParameterizedTypeReference<List<Oferta>>() {
                    });
            Map<Long, Oferta> porId = new LinkedHashMap<>();
            if (ofertas != null) {
                for (Oferta oferta : ofertas) {
                    porId.put(oferta.id(), oferta);
                }
            }
            return porId;
        } catch (RestClientResponseException error) {
            throw ErroresHttp.traducir(error, SERVICIO);
        } catch (RestClientException error) {
            throw ErroresHttp.noDisponible(SERVICIO);
        }
    }

    @Override
    public List<Long> idsDelNegocio(long negocioId) {
        try {
            List<Long> ids = restClient.get()
                    .uri("/v1/interno/negocios/{negocioId}/ofertas/ids", negocioId)
                    .retrieve()
                    .body(new ParameterizedTypeReference<List<Long>>() {
                    });
            return ids == null ? List.of() : ids;
        } catch (RestClientResponseException error) {
            throw ErroresHttp.traducir(error, SERVICIO);
        } catch (RestClientException error) {
            throw ErroresHttp.noDisponible(SERVICIO);
        }
    }

    private static ErrorDeNegocio noExiste() {
        return new ErrorDeNegocio(CodigoDeError.NO_EXISTE, "No encontramos lo que buscas.");
    }
}
