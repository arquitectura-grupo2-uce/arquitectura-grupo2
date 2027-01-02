package ec.edu.uce.camello.pruebas;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/** Servidor HTTP mínimo para simular Cuentas, Ofertas o Emparejamiento en las pruebas. */
public final class StubHttp implements AutoCloseable {

    private final HttpServer servidor;
    private final Map<String, Respuesta> respuestas = new ConcurrentHashMap<>();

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

    public void quitar(String ruta) {
        respuestas.remove(ruta);
    }

    public void limpiar() {
        respuestas.clear();
    }

    private void atender(HttpExchange intercambio) throws IOException {
        String ruta = intercambio.getRequestURI().getRawPath();
        String consulta = intercambio.getRequestURI().getRawQuery();
        String clave = consulta == null ? ruta : ruta + "?" + consulta;
        Respuesta respuesta = respuestas.get(clave);
        int estado = 200;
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

    private record Respuesta(int estado, String cuerpo) {
    }
}
