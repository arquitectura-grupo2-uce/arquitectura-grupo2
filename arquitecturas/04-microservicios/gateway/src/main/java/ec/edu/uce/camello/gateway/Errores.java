package ec.edu.uce.camello.gateway;

import java.net.URI;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;

/** Los errores propios del gateway, con el mismo formato que usa todo el contrato. */
final class Errores {

    private Errores() {
    }

    static ResponseEntity<ProblemDetail> noExiste() {
        return responder(crear(HttpStatus.NOT_FOUND, "NO_EXISTE", "No existe", "No encontramos lo que buscas."));
    }

    static ResponseEntity<ProblemDetail> direccionInvalida() {
        return responder(crear(HttpStatus.BAD_REQUEST,
                "DATOS_INVALIDOS", "Datos inválidos", "No pudimos leer los datos enviados."));
    }

    static ResponseEntity<ProblemDetail> servicioNoDisponible() {
        return responder(crear(HttpStatus.SERVICE_UNAVAILABLE,
                "SERVICIO_NO_DISPONIBLE", "Servicio no disponible", "Intenta de nuevo más tarde."));
    }

    static ResponseEntity<ProblemDetail> demasiadoGrande() {
        ProblemDetail error = crear(HttpStatus.BAD_REQUEST,
                "DATOS_INVALIDOS", "Datos inválidos", "Revisa los campos marcados.");
        error.setProperty("campos", List.of(Map.of("campo", "foto", "mensaje", "La foto pesa más de 5 MB.")));
        return responder(error);
    }

    private static ProblemDetail crear(HttpStatus estado, String codigo, String titulo, String detalle) {
        ProblemDetail error = ProblemDetail.forStatusAndDetail(estado, detalle);
        error.setType(URI.create("about:blank"));
        error.setTitle(titulo);
        error.setProperty("codigo", codigo);
        return error;
    }

    private static ResponseEntity<ProblemDetail> responder(ProblemDetail error) {
        return ResponseEntity.status(error.getStatus())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(error);
    }
}
