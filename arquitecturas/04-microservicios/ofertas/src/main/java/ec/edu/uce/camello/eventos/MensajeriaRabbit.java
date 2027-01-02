package ec.edu.uce.camello.eventos;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeoutException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import com.rabbitmq.client.BuiltinExchangeType;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;
import com.rabbitmq.client.MessageProperties;

import jakarta.annotation.PreDestroy;

/**
 * Publica en RabbitMQ (AMQP 0-9-1) con confirmación del broker.
 * La conexión se abre al primer envío: si RabbitMQ está caído el servicio
 * sigue funcionando y la bandeja de salida reintenta.
 */
@Component
@Primary
@ConditionalOnProperty(name = "camello.eventos.habilitado", havingValue = "true", matchIfMissing = true)
public class MensajeriaRabbit implements Mensajeria {

    private static final Logger registro = LoggerFactory.getLogger(MensajeriaRabbit.class);

    private final ConnectionFactory fabrica;
    private final String exchange;
    private final long confirmacionMs;
    private Connection conexion;
    private Channel canal;

    public MensajeriaRabbit(
            @Value("${camello.eventos.exchange:camello.eventos}") String exchange,
            @Value("${camello.eventos.host:localhost}") String host,
            @Value("${camello.eventos.puerto:5672}") int puerto,
            @Value("${camello.eventos.usuario:camello}") String usuario,
            @Value("${camello.eventos.clave:camello}") String clave,
            @Value("${camello.eventos.confirmacion-ms:5000}") long confirmacionMs) {
        this.exchange = exchange;
        this.confirmacionMs = confirmacionMs;
        this.fabrica = new ConnectionFactory();
        this.fabrica.setHost(host);
        this.fabrica.setPort(puerto);
        this.fabrica.setUsername(usuario);
        this.fabrica.setPassword(clave);
    }

    @Override
    public synchronized void publicar(String exchangeDestino, String routingKey, String cuerpo) {
        try {
            Channel actual = canalAbierto();
            actual.basicPublish(
                    exchangeDestino,
                    routingKey,
                    MessageProperties.PERSISTENT_TEXT_PLAIN,
                    cuerpo.getBytes(StandardCharsets.UTF_8));
            actual.waitForConfirmsOrDie(confirmacionMs);
        } catch (Exception error) {
            cerrar();
            registro.warn("No se pudo publicar {} en RabbitMQ: {}", routingKey, error.getMessage());
            throw new MensajeriaNoDisponible("No se pudo publicar el evento en RabbitMQ.", error);
        }
    }

    private Channel canalAbierto() throws IOException, TimeoutException {
        if (conexion == null || !conexion.isOpen()) {
            conexion = fabrica.newConnection("camello-ofertas-publicador");
        }
        if (canal == null || !canal.isOpen()) {
            canal = conexion.createChannel();
            canal.exchangeDeclare(exchange, BuiltinExchangeType.TOPIC, true);
            canal.confirmSelect();
        }
        return canal;
    }

    @PreDestroy
    public synchronized void cerrar() {
        if (canal != null && canal.isOpen()) {
            try {
                canal.close();
            } catch (Exception ignorada) {
                // Ya se está cerrando.
            }
        }
        canal = null;
        if (conexion != null && conexion.isOpen()) {
            try {
                conexion.close();
            } catch (Exception ignorada) {
                // Ya se está cerrando.
            }
        }
        conexion = null;
    }

    public static class MensajeriaNoDisponible extends RuntimeException {

        public MensajeriaNoDisponible(String mensaje, Throwable causa) {
            super(mensaje, causa);
        }
    }
}
