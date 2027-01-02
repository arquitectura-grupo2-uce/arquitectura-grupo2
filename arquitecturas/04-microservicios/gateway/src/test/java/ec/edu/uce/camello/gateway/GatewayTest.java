package ec.edu.uce.camello.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** Cuentas es un servidor de mentira que anota lo que recibe. Ofertas está apagado. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class GatewayTest {

    private static final HttpServer CUENTAS = encenderCuentas();

    private static String recibido;
    private static byte[] cuerpoRecibido;
    private static Headers cabecerasRecibidas;
    private static int estado;
    private static long demora;

    private final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    private int puerto;

    @DynamicPropertySource
    static void direcciones(DynamicPropertyRegistry propiedades) throws IOException {
        int puertoApagado;
        try (ServerSocket libre = new ServerSocket(0)) {
            puertoApagado = libre.getLocalPort();
        }
        propiedades.add("camello.servicios.cuentas",
                () -> "http://localhost:" + CUENTAS.getAddress().getPort());
        propiedades.add("camello.servicios.ofertas", () -> "http://localhost:" + puertoApagado);
        propiedades.add("camello.tiempo-respuesta-ms", () -> 500);
    }

    @BeforeEach
    void limpiar() {
        recibido = null;
        estado = 200;
        demora = 0;
    }

    @AfterAll
    static void apagarCuentas() {
        CUENTAS.stop(0);
    }

    @Test
    void pasaLaPeticionCompletaYDevuelveLaRespuestaIgual() throws Exception {
        estado = 201;
        byte[] cuerpo = "{\"nombre\":\"Ñandú\"}".getBytes(StandardCharsets.UTF_8);

        HttpResponse<String> respuesta = enviar(peticion("/negocios/yo?texto=caf%C3%A9&pagina=1")
                .header("Authorization", "Bearer token")
                .header("Content-Type", "application/json")
                .PUT(BodyPublishers.ofByteArray(cuerpo)));

        assertThat(recibido).isEqualTo("PUT /v1/negocios/yo?texto=caf%C3%A9&pagina=1");
        assertThat(cuerpoRecibido).isEqualTo(cuerpo);
        assertThat(cabecerasRecibidas.getFirst("Authorization")).isEqualTo("Bearer token");
        assertThat(respuesta.statusCode()).isEqualTo(201);
        assertThat(respuesta.body()).isEqualTo("{\"servicio\":\"cuentas\"}");
        assertThat(respuesta.headers().firstValue("Content-Type")).contains("application/json");
    }

    @Test
    void unErrorDelServicioLlegaIgualALaWeb() throws Exception {
        estado = 409;

        assertThat(enviar(peticion("/cuentas").POST(BodyPublishers.noBody())).statusCode()).isEqualTo(409);
    }

    @Test
    void elFormularioConFotoPasaSinCambios() throws Exception {
        byte[] formulario = "--x\r\nContent-Disposition: form-data; name=\"rol\"\r\n\r\nESTUDIANTE\r\n--x--\r\n"
                .getBytes(StandardCharsets.UTF_8);

        enviar(peticion("/cuentas").header("Content-Type", "multipart/form-data; boundary=x")
                .POST(BodyPublishers.ofByteArray(formulario)));

        assertThat(cuerpoRecibido).isEqualTo(formulario);
        assertThat(cabecerasRecibidas.getFirst("Content-Type")).isEqualTo("multipart/form-data; boundary=x");
    }

    @Test
    void unaDireccionMalEscritaDa400YNoLlegaAlServicio() throws Exception {
        // HttpClient no deja enviar un % suelto, así que se escribe la petición a mano.
        try (Socket conexion = new Socket("localhost", puerto)) {
            conexion.getOutputStream().write(
                    "GET /v1/catalogos?texto=%zz HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n\r\n"
                            .getBytes(StandardCharsets.US_ASCII));
            String respuesta = new String(conexion.getInputStream().readAllBytes(), StandardCharsets.UTF_8);

            assertThat(respuesta).startsWith("HTTP/1.1 400").contains("DATOS_INVALIDOS");
            assertThat(recibido).isNull();
        }
    }

    @Test
    void siUnServicioEstaApagadoAvisaYLosDemasSiguen() throws Exception {
        HttpResponse<String> respuesta = enviar(peticion("/ofertas/mias"));

        assertThat(respuesta.statusCode()).isEqualTo(503);
        assertThat(respuesta.body())
                .contains("\"codigo\":\"SERVICIO_NO_DISPONIBLE\"")
                .contains("Intenta de nuevo más tarde");
        assertThat(enviar(peticion("/catalogos")).statusCode()).isEqualTo(200);
    }

    @Test
    void siUnServicioTardaDemasiadoTambienAvisa() throws Exception {
        demora = 1500;

        assertThat(enviar(peticion("/catalogos")).statusCode()).isEqualTo(503);
    }

    @Test
    void lasRutasInternasNoSalen() throws Exception {
        HttpResponse<String> respuesta = enviar(peticion("/interno/cuentas/1/rol"));

        assertThat(respuesta.statusCode()).isEqualTo(404);
        assertThat(respuesta.body()).contains("\"codigo\":\"NO_EXISTE\"");
        assertThat(recibido).isNull();
    }

    @Test
    void unaFotoEnormeSeRechazaSinMolestarAlServicio() throws Exception {
        HttpResponse<String> respuesta = enviar(peticion("/cuentas")
                .POST(BodyPublishers.ofByteArray(new byte[6 * 1024 * 1024 + 1])));

        assertThat(respuesta.statusCode()).isEqualTo(400);
        assertThat(respuesta.body()).contains("La foto pesa más de 5 MB.");
        assertThat(recibido).isNull();
    }

    @Test
    void laSaludNoDependeDeLosServicios() throws Exception {
        assertThat(enviar(peticion("/salud")).body())
                .contains("\"estado\":\"ARRIBA\"").contains("\"arquitectura\":\"microservicios\"");
        assertThat(recibido).isNull();
    }

    private HttpRequest.Builder peticion(String ruta) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + "/v1" + ruta));
    }

    private HttpResponse<String> enviar(HttpRequest.Builder peticion) throws Exception {
        return http.send(peticion.build(), BodyHandlers.ofString());
    }

    private static HttpServer encenderCuentas() {
        try {
            HttpServer servidor = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            servidor.createContext("/", intercambio -> {
                recibido = intercambio.getRequestMethod() + " " + intercambio.getRequestURI();
                cabecerasRecibidas = intercambio.getRequestHeaders();
                cuerpoRecibido = intercambio.getRequestBody().readAllBytes();
                esperar(demora);
                byte[] respuesta = "{\"servicio\":\"cuentas\"}".getBytes(StandardCharsets.UTF_8);
                intercambio.getResponseHeaders().set("Content-Type", "application/json");
                intercambio.sendResponseHeaders(estado, respuesta.length);
                intercambio.getResponseBody().write(respuesta);
                intercambio.close();
            });
            // Un hilo por petición: una que se demora no frena a la siguiente.
            servidor.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
            servidor.start();
            return servidor;
        } catch (IOException error) {
            throw new IllegalStateException(error);
        }
    }

    private static void esperar(long milisegundos) {
        try {
            Thread.sleep(milisegundos);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
        }
    }
}
