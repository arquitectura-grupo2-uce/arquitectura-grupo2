package ec.edu.uce.camello.eventos;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Arma y encola los eventos de dominio de Ofertas en la bandeja de salida.
 * Se llama dentro de la transacción local: si la transacción se revierte,
 * el evento no sale.
 */
@Component
public class EventosDeOfertas {

    public static final String OFERTA_PUBLICADA = "OfertaPublicada";

    private final OutboxRepositorio outbox;
    private final Clock reloj;
    private final JsonMapper json = JsonMapper.builder().build();

    public EventosDeOfertas(OutboxRepositorio outbox, Clock reloj) {
        this.outbox = outbox;
        this.reloj = reloj;
    }

    public void encolarOfertaPublicada(long ofertaId, long negocioId, String categoria) {
        Map<String, Object> datos = new LinkedHashMap<>();
        datos.put("ofertaId", ofertaId);
        datos.put("negocioId", negocioId);
        datos.put("categoria", categoria);
        Instant ahora = reloj.instant();
        String id = UUID.randomUUID().toString();
        SobreDeEvento sobre = new SobreDeEvento(id, OFERTA_PUBLICADA, 1, ahora, json.valueToTree(datos));
        String cuerpo = json.writeValueAsString(sobre);
        outbox.guardar(id, OFERTA_PUBLICADA, "oferta.publicada", cuerpo, ahora);
    }
}
