package ec.edu.uce.camello.eventos;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import ec.edu.uce.camello.cuentas.dominio.Rol;

/**
 * Arma y encola PerfilActualizado en la bandeja de salida.
 * Nunca incluye sector, dirección ni correo en el evento.
 */
@Component
public class EventosDeCuentas {

    public static final String PERFIL_ACTUALIZADO = "PerfilActualizado";

    private final OutboxRepositorio outbox;
    private final Clock reloj;
    private final JsonMapper json = JsonMapper.builder().build();

    public EventosDeCuentas(OutboxRepositorio outbox, Clock reloj) {
        this.outbox = outbox;
        this.reloj = reloj;
    }

    public void encolarPerfilActualizado(long cuentaId, Rol rol) {
        Map<String, Object> datos = new LinkedHashMap<>();
        datos.put("cuentaId", cuentaId);
        datos.put("rol", rol.name());
        Instant ahora = reloj.instant();
        String id = UUID.randomUUID().toString();
        SobreDeEvento sobre = new SobreDeEvento(id, PERFIL_ACTUALIZADO, 1, ahora.toString(), datos);
        String cuerpo = json.writeValueAsString(sobre);
        outbox.guardar(id, PERFIL_ACTUALIZADO, "perfil.actualizado", cuerpo, ahora);
    }
}
