package ec.edu.uce.camello.cuentas.seguridad;

import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import ec.edu.uce.camello.dominio.errores.CodigoDeError;
import ec.edu.uce.camello.dominio.errores.ErrorDeNegocio;
import jakarta.servlet.http.HttpServletRequest;

/** Inyecta {@link SesionAutenticada} en los controladores que la reciben como parámetro. */
public class SesionActualArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parametro) {
        return SesionAutenticada.class.isAssignableFrom(parametro.getParameterType());
    }

    @Override
    public Object resolveArgument(
            MethodParameter parametro,
            ModelAndViewContainer contenedor,
            NativeWebRequest peticionWeb,
            WebDataBinderFactory fabrica) {
        HttpServletRequest peticion = peticionWeb.getNativeRequest(HttpServletRequest.class);
        SesionAutenticada sesion = peticion == null ? null : AutenticacionInterceptor.sesionDe(peticion);
        if (sesion == null) {
            throw new ErrorDeNegocio(CodigoDeError.SIN_SESION, "Inicia sesión para continuar.");
        }
        return sesion;
    }
}
