package ec.edu.uce.camello.adaptador.entrada.web;

import java.net.URI;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import ec.edu.uce.camello.dominio.errores.CampoInvalido;
import ec.edu.uce.camello.dominio.errores.CodigoDeError;
import ec.edu.uce.camello.dominio.errores.ErrorDeDatosInvalidos;
import ec.edu.uce.camello.dominio.errores.ErrorDeNegocio;

@RestControllerAdvice
public class ManejadorDeErrores {

    private static final Logger registro = LoggerFactory.getLogger(ManejadorDeErrores.class);

    @ExceptionHandler(ErrorDeDatosInvalidos.class)
    public ProblemDetail responderErrorDeDatosInvalidos(ErrorDeDatosInvalidos error) {
        return conCampos(error.campos());
    }

    @ExceptionHandler(ErrorDeNegocio.class)
    public ProblemDetail responderErrorDeNegocio(ErrorDeNegocio error) {
        return crearRespuesta(error.codigo(), error.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail responderDatosInvalidos(MethodArgumentNotValidException error) {
        List<CampoInvalido> campos = error.getFieldErrors().stream()
                .map(campo -> new CampoInvalido(campo.getField(), campo.getDefaultMessage()))
                .toList();
        return conCampos(campos);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ProblemDetail responderParametrosInvalidos(HandlerMethodValidationException error) {
        List<CampoInvalido> campos = error.getParameterValidationResults().stream()
                .map(resultado -> new CampoInvalido(
                        resultado.getMethodParameter().getParameterName(),
                        resultado.getResolvableErrors().getFirst().getDefaultMessage()))
                .toList();
        return conCampos(campos);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail responderParametroIlegible(MethodArgumentTypeMismatchException error) {
        return conCampos(List.of(new CampoInvalido(error.getName(), "Este valor no es válido")));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ProblemDetail responderParametroFaltante(MissingServletRequestParameterException error) {
        return conCampos(List.of(new CampoInvalido(error.getParameterName(), "Este dato es obligatorio")));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail responderCuerpoIlegible() {
        return crearRespuesta(CodigoDeError.DATOS_INVALIDOS, "No pudimos leer los datos enviados.");
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ProblemDetail responderFotoDemasiadoGrande() {
        return conCampos(List.of(new CampoInvalido("foto", "La foto pesa más de 5 MB.")));
    }

    @ExceptionHandler({MissingServletRequestPartException.class, MultipartException.class})
    public ProblemDetail responderFormularioIlegible() {
        return crearRespuesta(CodigoDeError.DATOS_INVALIDOS, "No pudimos leer los datos enviados.");
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ProblemDetail responderNoExiste() {
        return crearRespuesta(CodigoDeError.NO_EXISTE, "No encontramos lo que buscas.");
    }

    /** El detalle queda solo en el registro: la respuesta no debe mostrar datos internos. */
    @ExceptionHandler(Exception.class)
    public ProblemDetail responderErrorInesperado(Exception error) throws Exception {
        if (error instanceof ErrorResponse) {
            // Spring ya sabe responder estos, como el 405 o el 415.
            throw error;
        }
        registro.error("Error inesperado", error);
        return crearRespuesta(CodigoDeError.ERROR_INTERNO, "Algo salió mal. Inténtalo otra vez.");
    }

    private ProblemDetail conCampos(List<CampoInvalido> campos) {
        ProblemDetail respuesta = crearRespuesta(CodigoDeError.DATOS_INVALIDOS, "Revisa los campos marcados.");
        respuesta.setProperty("campos", campos);
        return respuesta;
    }

    private ProblemDetail crearRespuesta(CodigoDeError codigo, String detalle) {
        ProblemDetail respuesta = ProblemDetail.forStatusAndDetail(
                HttpStatusCode.valueOf(codigo.estado()), detalle);
        respuesta.setType(URI.create("about:blank"));
        respuesta.setTitle(codigo.titulo());
        respuesta.setProperty("codigo", codigo.name());
        return respuesta;
    }
}
