package ec.edu.uce.camello.eventos;

import java.nio.charset.StandardCharsets;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

import com.rabbitmq.client.BuiltinExchangeType;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;
import com.rabbitmq.client.Delivery;

/**
 * Escucha la cola de Emparejamiento en RabbitMQ (AMQP 0-9-1).
 * La cola, el intercambio y las ligas se declaran al conectar; si RabbitMQ
 * todavía no está arriba el servicio sigue arrancando y reintenta en segundo plano.
 */
@Component
@ConditionalOnProperty(name = "camello.eventos.habilitado", havingValue = "true", matchIfMissing = true)
public class EventosRabbit implements SmartLifecycle {

    private static final Logger registro = LoggerFactory.getLogger(EventosRabbit.class);

    private final ManejadorDeEventos manejador;
    private final String exchange;
    private final String cola;
    private final long reintentoMs;
    private final ConnectionFactory fabrica;

    private volatile boolean activo;
    private volatile Channel canal;
    private volatile Connection conexion;
    private Thread hilo;

    public EventosRabbit(
            ManejadorDeEventos manejador,
            @Value("${camello.eventos.exchange:camello.eventos}") String exchange,
            @Value("${camello.eventos.cola:emparejamiento.eventos}") String cola,
            @Value("${camello.eventos.host:localhost}") String host,
            @Value("${camello.eventos.puerto:5672}") int puerto,
            @Value("${camello.eventos.usuario:camello}") String usuario,
            @Value("${camello.eventos.clave:camello}") String clave,
            @Value("${camello.eventos.reintento-ms:3000}") long reintentoMs) {
        this.manejador = manejador;
        this.exchange = exchange;
        this.cola = cola;
        this.reintentoMs = reintentoMs;
        this.fabrica = new ConnectionFactory();
        this.fabrica.setHost(host);
        this.fabrica.setPort(puerto);
        this.fabrica.setUsername(usuario);
        this.fabrica.setPassword(clave);
        this.fabrica.setAutomaticRecoveryEnabled(false);
    }

    @Override
    public void start() {
        if (activo) {
            return;
        }
        activo = true;
        hilo = new Thread(this::escuchar, "emparejamiento-eventos");
        hilo.setDaemon(true);
        hilo.start();
    }

    @Override
    public void stop() {
        activo = false;
        cerrar();
        if (hilo != null) {
            hilo.interrupt();
        }
    }

    @Override
    public boolean isRunning() {
        return activo;
    }

    private void escuchar() {
        while (activo) {
            try {
                conectarYConsumir();
            } catch (Exception error) {
                if (activo) {
                    registro.warn("No se pudo escuchar RabbitMQ ({}): {}. Reintento en {} ms.",
                            exchange, error.getMessage(), reintentoMs);
                    dormir(reintentoMs);
                }
            } finally {
                cerrar();
            }
        }
    }

    private void conectarYConsumir() throws Exception {
        Connection nueva = fabrica.newConnection("camello-emparejamiento");
        conexion = nueva;
        Channel nuevoCanal = nueva.createChannel();
        canal = nuevoCanal;
        nuevoCanal.exchangeDeclare(exchange, BuiltinExchangeType.TOPIC, true);
        nuevoCanal.queueDeclare(cola, true, false, false, null);
        nuevoCanal.queueBind(cola, exchange, "postulacion.aceptada");
        nuevoCanal.queueBind(cola, exchange, "eleccion.deshecha");
        nuevoCanal.queueBind(cola, exchange, "trabajo.terminado");
        nuevoCanal.basicQos(1);
        nuevoCanal.basicConsume(cola, false, (etiqueta, entrega) -> atender(nuevoCanal, etiqueta, entrega),
                etiqueta -> {
                });
        registro.info("Escuchando la cola {} del intercambio {} en RabbitMQ.", cola, exchange);
        // El hilo queda vivo hasta que se cierre el canal o el proceso.
        Object bloqueo = new Object();
        synchronized (bloqueo) {
            while (activo && nuevoCanal.isOpen()) {
                bloqueo.wait(1000);
            }
        }
    }

    private void atender(Channel canalDeEntrega, String etiqueta, Delivery entrega) {
        String cuerpo = new String(entrega.getBody(), StandardCharsets.UTF_8);
        try {
            manejador.recibir(cuerpo);
            canalDeEntrega.basicAck(entrega.getEnvelope().getDeliveryTag(), false);
        } catch (Exception error) {
            registro.error("Fallo temporal al procesar un evento; se devuelve a la cola: {}",
                    error.getMessage());
            try {
                canalDeEntrega.basicNack(entrega.getEnvelope().getDeliveryTag(), false, true);
            } catch (Exception alNack) {
                registro.warn("No se pudo devolver el mensaje a la cola: {}", alNack.getMessage());
            }
            dormir(500);
        }
    }

    private void cerrar() {
        Channel actual = canal;
        canal = null;
        if (actual != null && actual.isOpen()) {
            try {
                actual.close();
            } catch (Exception ignorada) {
                // Ya se está cerrando.
            }
        }
        Connection actualConexion = conexion;
        conexion = null;
        if (actualConexion != null && actualConexion.isOpen()) {
            try {
                actualConexion.close();
            } catch (Exception ignorada) {
                // Ya se está cerrando.
            }
        }
    }

    private static void dormir(long milisegundos) {
        try {
            Thread.sleep(milisegundos);
        } catch (InterruptedException interrumpido) {
            Thread.currentThread().interrupt();
        }
    }
}
