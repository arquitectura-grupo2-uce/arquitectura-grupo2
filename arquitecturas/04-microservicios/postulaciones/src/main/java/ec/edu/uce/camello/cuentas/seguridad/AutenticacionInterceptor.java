package ec.edu.uce.camello.cuentas.seguridad;

import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;

import org.springframework.http.HttpHeaders;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import ec.edu.uce.camello.errores.CodigoDeError;
import ec.edu.uce.camello.errores.ErrorDeNegocio;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Valida el JWT de acceso que emite Cuentas. La firma y el vencimiento se revisan
 * en cada servicio con el secreto compartido; las rutas /interno son privadas de la red.
 */
public class AutenticacionInterceptor implements HandlerInterceptor {

    private static final String ATRIBUTO_SESION = AutenticacionInterceptor.class.getName() + ".sesion";

    private final TokensDeSesion tokens;
    private final Clock reloj;

    public AutenticacionInterceptor(TokensDeSesion tokens, Clock reloj) {
        this.tokens = tokens;
        this.reloj = reloj;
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
        TokensDeSesion.TokenDeAcceso datos = tokens.verificarAcceso(token, Instant.now(reloj));
        SesionAutenticada sesion = new SesionAutenticada(
                datos.cuentaId(), datos.sesionId(), datos.rol());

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
