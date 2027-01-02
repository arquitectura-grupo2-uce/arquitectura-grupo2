package ec.edu.uce.camello.eventos;

import java.time.Clock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Lee la bandeja de salida y publica los eventos pendientes.
 * Si el broker no confirma, deja el evento para el siguiente intento.
 */
@Component
public class PublicadorDeOutbox {

    private static final Logger registro = LoggerFactory.getLogger(PublicadorDeOutbox.class);

    private final OutboxRepositorio outbox;
    private final ObjectProvider<Mensajeria> mensajeria;
    private final Clock reloj;
    private final String exchange;
    private final int tamanoLote;

    public PublicadorDeOutbox(
            OutboxRepositorio outbox,
            ObjectProvider<Mensajeria> mensajeria,
            Clock reloj,
            @Value("${camello.eventos.exchange:camello.eventos}") String exchange,
            @Value("${camello.outbox.tamano-lote:50}") int tamanoLote) {
        this.outbox = outbox;
        this.mensajeria = mensajeria;
        this.reloj = reloj;
        this.exchange = exchange;
        this.tamanoLote = tamanoLote;
    }

    @Scheduled(
            fixedDelayString = "${camello.outbox.intervalo-ms:1500}",
            initialDelayString = "${camello.outbox.retraso-inicial-ms:2000}")
    public void publicarPendientes() {
        Mensajeria destino = mensajeria.getIfAvailable();
        if (destino == null) {
            return;
        }
        for (EventoPendiente evento : outbox.pendientes(tamanoLote)) {
            try {
                destino.publicar(exchange, evento.routingKey(), evento.cuerpo());
                outbox.marcarEnviado(evento.id(), reloj.instant());
                registro.info("Evento {} ({}) publicado en {}.", evento.tipo(), evento.id(), evento.routingKey());
            } catch (RuntimeException error) {
                outbox.registrarFallo(evento.id(), error.getMessage());
                registro.warn("No se pudo publicar {} ({}); queda para el siguiente intento: {}",
                        evento.tipo(), evento.id(), error.getMessage());
                // Si el broker está caído no tiene sentido intentar los demás en este ciclo.
                break;
            }
        }
    }
}
