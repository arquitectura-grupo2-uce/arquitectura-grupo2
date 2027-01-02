package ec.edu.uce.camello.eventos;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import ec.edu.uce.camello.ofertas.OfertaServicio;
import tools.jackson.databind.json.JsonMapper;

/**
 * Aplica el efecto de un evento y anota su id en la misma transacción local.
 * Si el mismo id vuelve a llegar, la llave primaria de evento_procesado
 * revierte todo y el mensaje se ignora.
 */
@Component
public class ProcesadorDeEvento {

    private final EventoProcesadoRepositorio procesados;
    private final OfertaServicio ofertas;
    private final JsonMapper json = JsonMapper.builder().build();

    public ProcesadorDeEvento(
            EventoProcesadoRepositorio procesados,
            OfertaServicio ofertas) {
        this.procesados = procesados;
        this.ofertas = ofertas;
    }

    @Transactional
    public void procesar(SobreDeEvento sobre) {
        procesados.registrar(sobre.id(), sobre.tipo());
        switch (sobre.tipo()) {
            case "PostulacionAceptada" -> cerrar(sobre);
            case "EleccionDeshecha" -> reabrir(sobre);
            default -> throw new EventoInvalido("Tipo de evento no soportado: " + sobre.tipo());
        }
    }

    private void cerrar(SobreDeEvento sobre) {
        DatosPostulacionAceptada datos = leer(sobre, DatosPostulacionAceptada.class);
        if (datos.ofertaId() == null || datos.ofertaId() <= 0) {
            throw new EventoInvalido("El evento PostulacionAceptada no trae ofertaId válido.");
        }
        ofertas.cerrarOferta(datos.ofertaId());
    }

    private void reabrir(SobreDeEvento sobre) {
        DatosEleccionDeshecha datos = leer(sobre, DatosEleccionDeshecha.class);
        if (datos.ofertaId() == null || datos.ofertaId() <= 0) {
            throw new EventoInvalido("El evento EleccionDeshecha no trae ofertaId válido.");
        }
        ofertas.reabrirOferta(datos.ofertaId());
    }

    private <T> T leer(SobreDeEvento sobre, Class<T> tipo) {
        if (sobre.datos() == null || sobre.datos().isNull()) {
            throw new EventoInvalido("El evento " + sobre.tipo() + " no trae datos.");
        }
        try {
            return json.treeToValue(sobre.datos(), tipo);
        } catch (RuntimeException error) {
            throw new EventoInvalido("Los datos de " + sobre.tipo() + " no son válidos.", error);
        }
    }
}
