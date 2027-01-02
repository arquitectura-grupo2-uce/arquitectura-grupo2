package ec.edu.uce.camello.pruebas;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.function.Function;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/** Servidor HTTP mínimo para simular Cuentas, Ofertas o Emparejamiento en las pruebas. */
public final class StubHttp implements AutoCloseable {

    private final HttpServer servidor;
    private final Map<String, Respuesta> respuestas = new ConcurrentHashMap<>();
    private final Map<String, Function<String, Respuesta>> dinamicas = new ConcurrentHashMap<>();
    private final Set<String> caidas = ConcurrentHashMap.newKeySet();

    public StubHttp() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", this::atender);
        servidor.setExecutor(Executors.newCachedThreadPool(tarea -> {
            Thread hilo = new Thread(tarea, "stub-http");
            hilo.setDaemon(true);
            return hilo;
        }));
        servidor.start();
    }

    public String url() {
        return "http://127.0.0.1:" + servidor.getAddress().getPort();
    }

    public void responder(String ruta, String json) {
        responder(ruta, 200, json);
    }

    public void responder(String ruta, int estado, String json) {
        respuestas.put(ruta, new Respuesta(estado, json));
    }

    /** Para rutas con consulta variable (por ejemplo ?ids=200,201). */
    public void responderDinamico(String ruta, Function<String, Respuesta> funcion) {
        dinamicas.put(ruta, funcion);
    }

    /** Corta la conexión sin responder, como si el servicio estuviera caído. */
    public void simularCaida(String ruta) {
        caidas.add(ruta);
    }

    public void quitar(String ruta) {
        respuestas.remove(ruta);
        dinamicas.remove(ruta);
    }

    public void limpiar() {
        respuestas.clear();
        dinamicas.clear();
        caidas.clear();
    }

    private void atender(HttpExchange intercambio) throws IOException {
        String ruta = intercambio.getRequestURI().getRawPath();
        if (caidas.contains(ruta)) {
            intercambio.close();
            return;
        }
        String consulta = intercambio.getRequestURI().getRawQuery();
        if (consulta != null) {
            consulta = URLDecoder.decode(consulta, StandardCharsets.UTF_8);
        }
        Respuesta respuesta = respuestas.get(consulta == null ? ruta : ruta + "?" + consulta);
        if (respuesta == null) {
            Function<String, Respuesta> dinamica = dinamicas.get(ruta);
            if (dinamica != null) {
                respuesta = dinamica.apply(consulta);
            }
        }
        int estado;
        String cuerpo;
        if (respuesta == null) {
            estado = 404;
            cuerpo = "{\"codigo\":\"NO_EXISTE\",\"detail\":\"No encontramos lo que buscas.\"}";
        } else {
            estado = respuesta.estado();
            cuerpo = respuesta.cuerpo();
        }
        byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);
        intercambio.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
        intercambio.sendResponseHeaders(estado, bytes.length);
        try (OutputStream salida = intercambio.getResponseBody()) {
            salida.write(bytes);
        }
    }

    @Override
    public void close() {
        servidor.stop(0);
    }

    public record Respuesta(int estado, String cuerpo) {

        public static Respuesta ok(String cuerpo) {
            return new Respuesta(200, cuerpo);
        }

        public static Respuesta error(int estado, String codigo, String detalle) {
            return new Respuesta(estado,
                    "{\"codigo\":\"" + codigo + "\",\"detail\":\"" + detalle + "\"}");
        }
    }
}
