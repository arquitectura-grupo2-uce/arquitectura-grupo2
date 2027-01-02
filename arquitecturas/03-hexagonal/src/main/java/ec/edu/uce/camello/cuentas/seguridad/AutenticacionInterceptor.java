package ec.edu.uce.camello.cuentas.seguridad;

import java.util.Arrays;

import org.springframework.http.HttpHeaders;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import ec.edu.uce.camello.cuentas.SesionServicio;
import ec.edu.uce.camello.dominio.errores.CodigoDeError;
import ec.edu.uce.camello.dominio.errores.ErrorDeNegocio;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Autentica las operaciones privadas con el token Bearer y aplica {@link RequiereRol}.
 * Las operaciones públicas se marcan con {@link Publico}.
 */
public class AutenticacionInterceptor implements HandlerInterceptor {

    private static final String ATRIBUTO_SESION = AutenticacionInterceptor.class.getName() + ".sesion";

    private final SesionServicio sesiones;

    public AutenticacionInterceptor(SesionServicio sesiones) {
        this.sesiones = sesiones;
    }

    @Override
    public boolean preHandle(HttpServletRequest peticion, HttpServletResponse respuesta, Object manejador) {
        if (!(manejador instanceof HandlerMethod metodo)) {
            return true;
        }
        if (metodo.hasMethodAnnotation(Publico.class)
                || metodo.getBeanType().isAnnotationPresent(Publico.class)) {
            return true;
        }

        String token = leerBearer(peticion.getHeader(HttpHeaders.AUTHORIZATION));
        if (token == null) {
            throw new ErrorDeNegocio(CodigoDeError.SIN_SESION, "Inicia sesión para continuar.");
        }
        SesionAutenticada sesion = sesiones.autenticar(token);

        RequiereRol requiere = metodo.getMethodAnnotation(RequiereRol.class);
        if (requiere == null) {
            requiere = metodo.getBeanType().getAnnotation(RequiereRol.class);
        }
        if (requiere != null && !Arrays.asList(requiere.value()).contains(sesion.rol())) {
            throw new ErrorDeNegocio(CodigoDeError.SIN_PERMISO, "Esta acción no te corresponde.");
        }

        peticion.setAttribute(ATRIBUTO_SESION, sesion);
        return true;
    }

    public static SesionAutenticada sesionDe(HttpServletRequest peticion) {
        return (SesionAutenticada) peticion.getAttribute(ATRIBUTO_SESION);
    }

    private static String leerBearer(String cabecera) {
        if (cabecera == null) {
            return null;
        }
        String limpia = cabecera.trim();
        if (limpia.length() <= 7 || !limpia.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return null;
        }
        String token = limpia.substring(7).trim();
        return token.isEmpty() ? null : token;
    }
}
