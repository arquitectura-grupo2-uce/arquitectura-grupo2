package ec.edu.uce.pruebas;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import ec.edu.uce.camello.dominio.cuentas.Rol;
import ec.edu.uce.camello.cuentas.seguridad.Publico;
import ec.edu.uce.camello.cuentas.seguridad.RequiereRol;
import ec.edu.uce.camello.cuentas.seguridad.SesionAutenticada;

/**
 * Reloj manipulable y controlador de prueba para verificar la autenticación y los roles
 * sin depender de endpoints de otras tarjetas.
 */
@TestConfiguration(proxyBeanMethods = false)
public class ConfiguracionDeCuentasDePrueba {

    public static final Instant INICIO = Instant.parse("2026-01-15T12:00:00Z");

    @Bean
    @Primary
    public RelojDePrueba relojDePrueba() {
        return new RelojDePrueba(INICIO);
    }

    /** Reloj que las pruebas pueden fijar y avanzar a voluntad. */
    public static final class RelojDePrueba extends Clock {

        private volatile Instant ahora;

        public RelojDePrueba(Instant inicio) {
            this.ahora = inicio;
        }

        public void fijar(Instant instante) {
            this.ahora = instante;
        }

        public void avanzar(Duration duracion) {
            this.ahora = this.ahora.plus(duracion);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zona) {
            return this;
        }

        @Override
        public Instant instant() {
            return ahora;
        }
    }

    /**
     * Vive fuera del paquete escaneado por la aplicación y se registra solo como bean de prueba,
     * para no aparecer en contextos de otros controladores.
     */
    @Controller
    @RequestMapping
    @ResponseBody
    public static final class ControladorDeRolesDePrueba {

        @GetMapping("/prueba/publico")
        @Publico
        public Map<String, Object> publico() {
            return Map.of("publico", true);
        }

        @GetMapping("/prueba/autenticado")
        public Map<String, Object> autenticado(SesionAutenticada sesion) {
            Map<String, Object> respuesta = new LinkedHashMap<>();
            respuesta.put("cuentaId", sesion.cuentaId());
            respuesta.put("sesionId", sesion.sesionId());
            respuesta.put("rol", sesion.rol().name());
            return respuesta;
        }

        @GetMapping("/prueba/estudiante")
        @RequiereRol(Rol.ESTUDIANTE)
        public Map<String, Object> soloEstudiante(SesionAutenticada sesion) {
            return Map.of("funcion", "estudiante", "cuentaId", sesion.cuentaId());
        }

        @GetMapping("/prueba/empleador")
        @RequiereRol(Rol.EMPLEADOR)
        public Map<String, Object> soloEmpleador(SesionAutenticada sesion) {
            return Map.of("funcion", "empleador", "cuentaId", sesion.cuentaId());
        }
    }
}
