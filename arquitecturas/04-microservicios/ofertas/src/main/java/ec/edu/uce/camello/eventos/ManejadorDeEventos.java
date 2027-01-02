package ec.edu.uce.camello.eventos;

import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;

import tools.jackson.databind.json.JsonMapper;

/**
 * Recibe el JSON del mensaje, lo interpreta y delega en ProcesadorDeEvento.
 * Un evento ya procesado (mismo id) se ignora sin cambiar nada, y un mensaje
 * ilegible se descarta para no bloquear la cola.
 */
@Component
public class ManejadorDeEventos {

    private static final Logger registro = LoggerFactory.getLogger(ManejadorDeEventos.class);
    private static final Set<String> TIPOS = Set.of("PostulacionAceptada", "EleccionDeshecha");

    private final ProcesadorDeEvento procesador;
    private final JsonMapper json = JsonMapper.builder().build();

    public ManejadorDeEventos(ProcesadorDeEvento procesador) {
        this.procesador = procesador;
    }

    public void recibir(String cuerpo) {
        SobreDeEvento sobre;
        try {
            sobre = json.readValue(cuerpo, SobreDeEvento.class);
        } catch (RuntimeException error) {
            registro.error("Mensaje con JSON inválido, se descarta: {}", error.getMessage());
            return;
        }
        if (sobre.id() == null || sobre.id().isBlank() || sobre.tipo() == null || sobre.tipo().isBlank()) {
            registro.error("Mensaje sin id o sin tipo, se descarta.");
            return;
        }
        if (!TIPOS.contains(sobre.tipo())) {
            registro.info("Evento {} no le interesa a Ofertas; se ignora.", sobre.tipo());
            return;
        }
        try {
            procesador.procesar(sobre);
            registro.info("Evento {} ({}) procesado.", sobre.tipo(), sobre.id());
        } catch (DuplicateKeyException yaProcesado) {
            registro.info("Evento {} ({}) ya estaba procesado; no se cambia nada.",
                    sobre.tipo(), sobre.id());
        } catch (EventoInvalido invalido) {
            registro.error("Evento {} ({}) inválido: {}", sobre.tipo(), sobre.id(), invalido.getMessage());
        }
    }
}
