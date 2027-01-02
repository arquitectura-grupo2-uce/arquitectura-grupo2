package ec.edu.uce.camello.clientes;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import ec.edu.uce.camello.cuentas.DatosDelLocal;
import ec.edu.uce.camello.cuentas.dominio.Rol;
import ec.edu.uce.camello.errores.CodigoDeError;
import ec.edu.uce.camello.errores.ErrorDeNegocio;

/**
 * Cliente HTTP hacia Cuentas. Usa los endpoints internos:
 * GET /v1/interno/negocios/{id}/local, GET /v1/interno/negocios/locales y
 * GET /v1/interno/cuentas/{id}/rol.
 */
@Component
public class CuentasRemotasHttp implements CuentasRemotas {

    private static final String SERVICIO = "Cuentas";

    private final RestClient restClient;

    public CuentasRemotasHttp(
            @Value("${camello.servicios.cuentas.url}") String url,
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
    public Optional<DatosDelLocal> buscarLocal(long negocioId) {
        try {
            DatosDelLocal local = restClient.get()
                    .uri("/v1/interno/negocios/{id}/local", negocioId)
                    .retrieve()
                    .body(DatosDelLocal.class);
            return Optional.ofNullable(local);
        } catch (RestClientResponseException error) {
            if (error.getStatusCode().value() == 404) {
                return Optional.empty();
            }
            throw ErroresHttp.traducir(error, SERVICIO);
        } catch (RestClientException error) {
            throw ErroresHttp.noDisponible(SERVICIO);
        }
    }

    @Override
    public Map<Long, DatosDelLocal> consultarLocales() {
        try {
            List<NegocioConId> locales = restClient.get()
                    .uri("/v1/interno/negocios/locales")
                    .retrieve()
                    .body(new ParameterizedTypeReference<List<NegocioConId>>() {
                    });
            Map<Long, DatosDelLocal> porId = new LinkedHashMap<>();
            if (locales != null) {
                for (NegocioConId local : locales) {
                    porId.put(local.negocioId(), new DatosDelLocal(local.nombre(), local.barrio()));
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
    public Rol buscarRol(long cuentaId) {
        try {
            RolDeCuenta cuenta = restClient.get()
                    .uri("/v1/interno/cuentas/{id}/rol", cuentaId)
                    .retrieve()
                    .body(RolDeCuenta.class);
            if (cuenta == null || cuenta.rol() == null) {
                throw new ErrorDeNegocio(CodigoDeError.NO_EXISTE, "No encontramos lo que buscas.");
            }
            return cuenta.rol();
        } catch (RestClientResponseException error) {
            if (error.getStatusCode().value() == 404) {
                throw new ErrorDeNegocio(CodigoDeError.NO_EXISTE, "No encontramos lo que buscas.");
            }
            throw ErroresHttp.traducir(error, SERVICIO);
        } catch (RestClientException error) {
            throw ErroresHttp.noDisponible(SERVICIO);
        }
    }

    record NegocioConId(long negocioId, String nombre, String barrio) {
    }

    record RolDeCuenta(Rol rol) {
    }
}
