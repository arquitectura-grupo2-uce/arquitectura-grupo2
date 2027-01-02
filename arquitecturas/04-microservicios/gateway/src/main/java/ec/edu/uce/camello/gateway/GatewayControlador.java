package ec.edu.uce.camello.gateway;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpResponse;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** La única puerta para la web. No tiene reglas de negocio: solo busca el servicio y le pasa la petición. */
@RestController
public class GatewayControlador {

    private static final int MAXIMO_DEL_CUERPO = 6 * 1024 * 1024;
    private static final List<String> CABECERAS_DE_LA_PETICION = List.of(
            HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE, HttpHeaders.ACCEPT);
    private static final List<String> CABECERAS_DE_LA_RESPUESTA = List.of(
            HttpHeaders.CONTENT_TYPE, HttpHeaders.CACHE_CONTROL, HttpHeaders.LOCATION, HttpHeaders.ALLOW,
            "X-Content-Type-Options");

    private final ClienteDeServicios servicios;

    public GatewayControlador(ClienteDeServicios servicios) {
        this.servicios = servicios;
    }

    /** El gateway responde por sí mismo: dice si él está arriba, no si lo están los cuatro servicios. */
    @GetMapping("/salud")
    public Map<String, String> consultarSalud() {
        return Map.of("estado", "ARRIBA", "arquitectura", "microservicios");
    }

    @RequestMapping("/**")
    public ResponseEntity<?> pasar(HttpServletRequest peticion) throws IOException {
        String ruta = peticion.getRequestURI().substring(peticion.getContextPath().length());
        Optional<Servicio> servicio = TablaDeRutas.buscar(ruta);
        if (servicio.isEmpty()) {
            return Errores.noExiste();
        }
        if (!sePuedeLeer(conConsulta(peticion))) {
            return Errores.direccionInvalida();
        }
        byte[] cuerpo = peticion.getInputStream().readNBytes(MAXIMO_DEL_CUERPO + 1);
        if (cuerpo.length > MAXIMO_DEL_CUERPO) {
            return Errores.demasiadoGrande();
        }
        return servicios.enviar(
                        servicio.get(), peticion.getMethod(), conConsulta(peticion), cabecerasDe(peticion), cuerpo)
                .<ResponseEntity<?>>map(GatewayControlador::copiar)
                .orElseGet(Errores::servicioNoDisponible);
    }

    /** Tomcat deja pasar direcciones mal escritas, como un % suelto, que no se pueden reenviar. */
    private static boolean sePuedeLeer(String direccion) {
        try {
            new URI(direccion);
            return true;
        } catch (URISyntaxException error) {
            return false;
        }
    }

    private static String conConsulta(HttpServletRequest peticion) {
        String consulta = peticion.getQueryString();
        return consulta == null ? peticion.getRequestURI() : peticion.getRequestURI() + "?" + consulta;
    }

    private static Map<String, String> cabecerasDe(HttpServletRequest peticion) {
        Map<String, String> cabeceras = new LinkedHashMap<>();
        for (String nombre : CABECERAS_DE_LA_PETICION) {
            String valor = peticion.getHeader(nombre);
            if (valor != null) {
                cabeceras.put(nombre, valor);
            }
        }
        return cabeceras;
    }

    private static ResponseEntity<byte[]> copiar(HttpResponse<byte[]> respuesta) {
        HttpHeaders cabeceras = new HttpHeaders();
        for (String nombre : CABECERAS_DE_LA_RESPUESTA) {
            respuesta.headers().firstValue(nombre).ifPresent(valor -> cabeceras.set(nombre, valor));
        }
        return ResponseEntity.status(respuesta.statusCode()).headers(cabeceras).body(respuesta.body());
    }
}
