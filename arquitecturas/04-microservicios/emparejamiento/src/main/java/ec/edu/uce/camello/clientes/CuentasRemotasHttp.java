package ec.edu.uce.camello.clientes;

import java.time.Duration;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import ec.edu.uce.camello.cuentas.PerfilDelEstudiante;
import ec.edu.uce.camello.errores.CodigoDeError;
import ec.edu.uce.camello.errores.ErrorDeNegocio;

@Component
public class CuentasRemotasHttp implements CuentasRemotas {

    private final RestClient restClient;

    public CuentasRemotasHttp(
            @Value("${camello.servicios.cuentas.url}") String url,
            @Value("${camello.servicios.tiempo-conexion-ms:1500}") long tiempoConexionMs,
            @Value("${camello.servicios.tiempo-lectura-ms:3000}") long tiempoLecturaMs) {
        SimpleClientHttpRequestFactory peticiones = new SimpleClientHttpRequestFactory();
        peticiones.setConnectTimeout(Duration.ofMillis(tiempoConexionMs));
        peticiones.setReadTimeout(Duration.ofMillis(tiempoLecturaMs));
        this.restClient = RestClient.builder()
                .baseUrl(sinBarraFinal(url))
                .requestFactory(peticiones)
                .build();
    }

    @Override
    public Optional<PerfilDelEstudiante> buscarPerfil(long estudianteId) {
        try {
            PerfilDelEstudiante perfil = restClient.get()
                    .uri("/v1/interno/estudiantes/{id}/perfil", estudianteId)
                    .retrieve()
                    .body(PerfilDelEstudiante.class);
            return Optional.ofNullable(perfil);
        } catch (RestClientResponseException error) {
            if (error.getStatusCode().value() == 404) {
                return Optional.empty();
            }
            throw noDisponible(error);
        } catch (RestClientException error) {
            throw noDisponible(error);
        }
    }

    private static ErrorDeNegocio noDisponible(Exception error) {
        return new ErrorDeNegocio(
                CodigoDeError.SERVICIO_NO_DISPONIBLE,
                "El servicio de Cuentas no está disponible. Intenta de nuevo más tarde.");
    }

    static String sinBarraFinal(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
