package ec.edu.uce.camello.eventos;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import ec.edu.uce.camello.ofertas.Oferta;
import ec.edu.uce.camello.postulaciones.Postulacion;
import ec.edu.uce.camello.postulaciones.TrabajoGuardado;

/**
 * Arma y encola los eventos de dominio en la bandeja de salida.
 * Se llama dentro de la transacción local: si la transacción se revierte,
 * el evento no sale.
 */
@Component
public class EventosDePostulaciones {

    public static final String POSTULACION_ACEPTADA = "PostulacionAceptada";
    public static final String ELECCION_DESHCECHA = "EleccionDeshecha";
    public static final String TRABAJO_TERMINADO = "TrabajoTerminado";
    public static final String CALIFICACIONES_VISIBLES = "CalificacionesVisibles";

    private final OutboxRepositorio outbox;
    private final Clock reloj;
    private final JsonMapper json = JsonMapper.builder().build();

    public EventosDePostulaciones(OutboxRepositorio outbox, Clock reloj) {
        this.outbox = outbox;
        this.reloj = reloj;
    }

    public void encolarPostulacionAceptada(Postulacion postulacion, Oferta oferta, long trabajoId) {
        Map<String, Object> datos = new LinkedHashMap<>();
        datos.put("postulacionId", postulacion.id());
        datos.put("ofertaId", oferta.id());
        datos.put("estudianteId", postulacion.estudianteId());
        datos.put("trabajoId", trabajoId);
        datos.put("tituloOferta", oferta.titulo());
        datos.put("turno", oferta.turno());
        datos.put("categoria", oferta.categoria());
        encolar(POSTULACION_ACEPTADA, "postulacion.aceptada", datos);
    }

    public void encolarEleccionDeshecha(Postulacion postulacion, Oferta oferta, long trabajoId) {
        Map<String, Object> datos = new LinkedHashMap<>();
        datos.put("postulacionId", postulacion.id());
        datos.put("ofertaId", oferta.id());
        datos.put("estudianteId", postulacion.estudianteId());
        datos.put("trabajoId", trabajoId);
        encolar(ELECCION_DESHCECHA, "eleccion.deshecha", datos);
    }

    public void encolarTrabajoTerminado(TrabajoGuardado trabajo, Oferta oferta) {
        Map<String, Object> datos = new LinkedHashMap<>();
        datos.put("trabajoId", trabajo.id());
        datos.put("ofertaId", oferta.id());
        datos.put("estudianteId", trabajo.estudianteId());
        datos.put("categoria", oferta.categoria());
        encolar(TRABAJO_TERMINADO, "trabajo.terminado", datos);
    }

    public void encolarCalificacionesVisibles(
            TrabajoGuardado trabajo, Oferta oferta, String periodo) {
        Map<String, Object> datos = new LinkedHashMap<>();
        datos.put("trabajoId", trabajo.id());
        datos.put("ofertaId", oferta.id());
        datos.put("estudianteId", trabajo.estudianteId());
        datos.put("negocioId", oferta.negocioId());
        datos.put("periodo", periodo);
        encolar(CALIFICACIONES_VISIBLES, "calificaciones.visibles", datos);
    }

    private void encolar(String tipo, String routingKey, Map<String, Object> datos) {
        Instant ahora = reloj.instant();
        String id = UUID.randomUUID().toString();
        SobreDeEvento sobre = new SobreDeEvento(id, tipo, 1, ahora.toString(), datos);
        String cuerpo = json.writeValueAsString(sobre);
        outbox.guardar(id, tipo, routingKey, cuerpo, ahora);
    }
}
