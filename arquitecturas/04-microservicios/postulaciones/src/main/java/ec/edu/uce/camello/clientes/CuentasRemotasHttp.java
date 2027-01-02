package ec.edu.uce.camello.clientes;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import ec.edu.uce.camello.cuentas.DatosDelPostulante;
import ec.edu.uce.camello.cuentas.dominio.Rol;
import ec.edu.uce.camello.errores.CodigoDeError;
import ec.edu.uce.camello.errores.ErrorDeNegocio;

/**
 * Cliente HTTP hacia Cuentas. Espera los endpoints internos acordados:
 * GET /v1/interno/estudiantes/{id}/postulante, GET /v1/interno/negocios/{id}/direccion
 * y GET /v1/interno/cuentas/{id}/rol.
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
    public DatosDelPostulante buscarPostulante(long estudianteId) {
        try {
            DatosDelPostulante datos = restClient.get()
                    .uri("/v1/interno/estudiantes/{id}/postulante", estudianteId)
                    .retrieve()
                    .body(DatosDelPostulante.class);
            if (datos == null) {
                throw noExiste();
            }
            return datos;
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
    public String buscarDireccion(long negocioId) {
        try {
            Direccion direccion = restClient.get()
                    .uri("/v1/interno/negocios/{id}/direccion", negocioId)
                    .retrieve()
                    .body(Direccion.class);
            if (direccion == null || direccion.direccion() == null) {
                throw noExiste();
            }
            return direccion.direccion();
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
    public Rol buscarRol(long cuentaId) {
        try {
            RolDeCuenta cuenta = restClient.get()
                    .uri("/v1/interno/cuentas/{id}/rol", cuentaId)
                    .retrieve()
                    .body(RolDeCuenta.class);
            if (cuenta == null || cuenta.rol() == null) {
                throw noExiste();
            }
            return cuenta.rol();
        } catch (RestClientResponseException error) {
            if (error.getStatusCode().value() == 404) {
                throw noExiste();
            }
            throw ErroresHttp.traducir(error, SERVICIO);
        } catch (RestClientException error) {
            throw ErroresHttp.noDisponible(SERVICIO);
        }
    }

    private static ErrorDeNegocio noExiste() {
        return new ErrorDeNegocio(CodigoDeError.NO_EXISTE, "No encontramos lo que buscas.");
    }

    record Direccion(String direccion) {
    }

    record RolDeCuenta(Rol rol) {
    }
}
