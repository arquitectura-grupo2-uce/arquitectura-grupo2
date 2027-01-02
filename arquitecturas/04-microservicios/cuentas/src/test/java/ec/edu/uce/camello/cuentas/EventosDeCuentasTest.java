package ec.edu.uce.camello.cuentas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;

import ec.edu.uce.camello.CuentasAplicacion;
import ec.edu.uce.camello.cuentas.dominio.Rol;
import ec.edu.uce.camello.eventos.Mensajeria;
import ec.edu.uce.camello.eventos.PublicadorDeOutbox;
import ec.edu.uce.pruebas.ConfiguracionDeCuentasDePrueba;
import tools.jackson.databind.JsonNode;

/** Publicación transaccional y privacidad de PerfilActualizado al guardar perfiles. */
@ActiveProfiles("test")
@SpringBootTest(
        classes = {CuentasAplicacion.class, ConfiguracionDeCuentasDePrueba.class},
        properties = {
                "camello.cuentas.directorio-fotos=target/fotos-de-prueba",
                "camello.correo.archivo=target/correo-de-prueba/bandeja.log"
        })
@Import(EventosDeCuentasTest.ConfiguracionMensajeriaDePrueba.class)
class EventosDeCuentasTest extends IntegracionDeCuentasBase {

    @Autowired
    private PublicadorDeOutbox publicador;

    @Autowired
    private MensajeriaDePrueba mensajeria;

    @BeforeEach
    void limpiarEventos() {
        jdbc.update("DELETE FROM evento_saliente");
        mensajeria.limpiar();
    }

    @Test
    void alGuardarPerfilDeEstudianteEncolaPerfilActualizadoSoloConCuentaIdYRol() throws Exception {
        long estudiante = crearCuenta(Rol.ESTUDIANTE, "Ana Pérez");
        String sesion = sesionDe(estudiante, Rol.ESTUDIANTE);
        Map<String, Object> perfil = Map.of(
                "carrera", "Sistemas de Información",
                "semestre", 7,
                "fechaNacimiento", "2004-05-10",
                "habilidades", List.of("Computadoras", "Páginas web"),
                "sector", "La Floresta",
                "clases", List.of(Map.of(
                        "dia", "LUNES", "desde", "08:00", "hasta", "10:00", "materia", "Programación Web")),
                "elecciones", List.of("ARREGLAR", "CREAR", "ORGANIZAR", "ATENDER", "ENSENAR", "ARREGLAR"));

        mockMvc.perform(put("/estudiantes/yo")
                        .header(HttpHeaders.AUTHORIZATION, sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(perfil)))
                .andExpect(status().isOk());

        publicador.publicarPendientes();
        publicador.publicarPendientes();

        assertThat(mensajeria.envios()).hasSize(1);
        var envio = mensajeria.envios().getFirst();
        assertThat(envio.exchange()).isEqualTo("camello.eventos");
        assertThat(envio.routingKey()).isEqualTo("perfil.actualizado");

        JsonNode sobre = JSON.readTree(envio.cuerpo());
        assertThat(sobre.path("tipo").asString()).isEqualTo("PerfilActualizado");
        assertThat(sobre.path("version").asInt()).isEqualTo(1);
        JsonNode datos = sobre.path("datos");
        assertThat(datos.size()).isEqualTo(2);
        assertThat(datos.path("cuentaId").asLong()).isEqualTo(estudiante);
        assertThat(datos.path("rol").asString()).isEqualTo("ESTUDIANTE");
        assertThat(envio.cuerpo()).doesNotContain("sector", "direccion", "correo", "La Floresta", "@");
    }

    @Test
    void alGuardarPerfilDeNegocioEncolaPerfilActualizadoSoloConCuentaIdYRol() throws Exception {
        long negocio = crearCuenta(Rol.EMPLEADOR, "Raúl Mena");
        String sesion = sesionDe(negocio, Rol.EMPLEADOR);
        Map<String, Object> perfil = Map.of(
                "nombreNegocio", "Librería El Portal",
                "tipo", "Librería",
                "barrio", "La Floresta",
                "buscaAyudaEn", List.of("Computadoras"),
                "estilos", List.of(
                        "EXPLICA_AL_INICIO", "TRANQUILO", "ENSENA_DESDE_CERO",
                        "HORARIO_CONVERSABLE", "EN_EQUIPO"),
                "promesas", List.of("DA_ALMUERZO"),
                "direccion", "Calle de ejemplo N24-10",
                "pideRevisionDe", List.of("IDENTIDAD"));

        mockMvc.perform(put("/negocios/yo")
                        .header(HttpHeaders.AUTHORIZATION, sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(perfil)))
                .andExpect(status().isOk());

        publicador.publicarPendientes();

        assertThat(mensajeria.envios()).hasSize(1);
        var envio = mensajeria.envios().getFirst();
        assertThat(envio.routingKey()).isEqualTo("perfil.actualizado");

        JsonNode datos = JSON.readTree(envio.cuerpo()).path("datos");
        assertThat(datos.size()).isEqualTo(2);
        assertThat(datos.path("cuentaId").asLong()).isEqualTo(negocio);
        assertThat(datos.path("rol").asString()).isEqualTo("EMPLEADOR");
        assertThat(envio.cuerpo()).doesNotContain(
                "sector", "direccion", "correo", "Calle de ejemplo", "La Floresta", "@");
    }

    @Test
    void siFallaLaValidacionNoGuardaEventoYSiRabbitFallaReintentaLuego() throws Exception {
        long estudiante = crearCuenta(Rol.ESTUDIANTE, "Ana Pérez");
        String sesion = sesionDe(estudiante, Rol.ESTUDIANTE);

        mockMvc.perform(put("/estudiantes/yo")
                        .header(HttpHeaders.AUTHORIZATION, sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM evento_saliente", Integer.class)).isZero();

        long negocio = crearCuenta(Rol.EMPLEADOR, "Raúl Mena");
        Map<String, Object> perfil = Map.of(
                "nombreNegocio", "Librería El Portal",
                "tipo", "Librería",
                "barrio", "La Floresta",
                "buscaAyudaEn", List.of("Computadoras"),
                "estilos", List.of(
                        "EXPLICA_AL_INICIO", "TRANQUILO", "ENSENA_DESDE_CERO",
                        "HORARIO_CONVERSABLE", "EN_EQUIPO"),
                "promesas", List.of("DA_ALMUERZO"),
                "direccion", "Calle de ejemplo N24-10",
                "pideRevisionDe", List.of("IDENTIDAD"));
        mockMvc.perform(put("/negocios/yo")
                        .header(HttpHeaders.AUTHORIZATION, sesionDe(negocio, Rol.EMPLEADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(perfil)))
                .andExpect(status().isOk());

        mensajeria.simularCaida(true);
        publicador.publicarPendientes();
        assertThat(mensajeria.envios()).isEmpty();
        Map<String, Object> fallido = jdbc.queryForMap(
                "SELECT enviado_en, intentos, ultimo_error FROM evento_saliente");
        assertThat(fallido.get("enviado_en")).isNull();
        assertThat(fallido.get("intentos")).isEqualTo(1);
        assertThat(fallido.get("ultimo_error").toString()).contains("RabbitMQ no responde");

        mensajeria.simularCaida(false);
        publicador.publicarPendientes();
        assertThat(mensajeria.envios()).hasSize(1);
        Map<String, Object> enviado = jdbc.queryForMap(
                "SELECT enviado_en, intentos, ultimo_error FROM evento_saliente");
        assertThat(enviado.get("enviado_en")).isNotNull();
        assertThat(enviado.get("intentos")).isEqualTo(2);
        assertThat(enviado.get("ultimo_error")).isNull();
    }

    @TestConfiguration
    static class ConfiguracionMensajeriaDePrueba {

        @Bean
        MensajeriaDePrueba mensajeriaDePrueba() {
            return new MensajeriaDePrueba();
        }
    }

    static class MensajeriaDePrueba implements Mensajeria {

        private final List<Envio> envios = new CopyOnWriteArrayList<>();
        private volatile boolean caido;

        @Override
        public void publicar(String exchange, String routingKey, String cuerpo) {
            if (caido) {
                throw new IllegalStateException("RabbitMQ no responde");
            }
            envios.add(new Envio(exchange, routingKey, cuerpo));
        }

        List<Envio> envios() {
            return List.copyOf(envios);
        }

        void simularCaida(boolean caido) {
            this.caido = caido;
        }

        void limpiar() {
            envios.clear();
            caido = false;
        }

        record Envio(String exchange, String routingKey, String cuerpo) {
        }
    }
}
