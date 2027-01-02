package ec.edu.uce.camello.eventos;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import ec.edu.uce.camello.emparejamiento.ExperienciaRepositorio;
import ec.edu.uce.camello.emparejamiento.OcupacionRepositorio;
import tools.jackson.databind.json.JsonMapper;

/**
 * Aplica el efecto de un evento y anota su id en la misma transacción local.
 * Si el mismo id vuelve a llegar, la llave primaria de evento_procesado
 * revierte todo y el mensaje se ignora.
 */
@Component
public class ProcesadorDeEvento {

    private final EventoProcesadoRepositorio procesados;
    private final OcupacionRepositorio ocupaciones;
    private final ExperienciaRepositorio experiencia;
    private final JsonMapper json = JsonMapper.builder().build();

    public ProcesadorDeEvento(
            EventoProcesadoRepositorio procesados,
            OcupacionRepositorio ocupaciones,
            ExperienciaRepositorio experiencia) {
        this.procesados = procesados;
        this.ocupaciones = ocupaciones;
        this.experiencia = experiencia;
    }

    @Transactional
    public void procesar(SobreDeEvento sobre) {
        procesados.registrar(sobre.id(), sobre.tipo());
        switch (sobre.tipo()) {
            case "PostulacionAceptada" -> aceptar(sobre);
            case "EleccionDeshecha" -> deshacer(sobre);
            case "TrabajoTerminado" -> terminar(sobre);
            default -> throw new EventoInvalido("Tipo de evento no soportado: " + sobre.tipo());
        }
    }

    private void aceptar(SobreDeEvento sobre) {
        DatosPostulacionAceptada datos = leer(sobre, DatosPostulacionAceptada.class);
        ocupaciones.ocupar(
                datos.estudianteId(),
                datos.trabajoId(),
                datos.tituloOferta(),
                datos.turno());
    }

    private void deshacer(SobreDeEvento sobre) {
        DatosEleccionDeshecha datos = leer(sobre, DatosEleccionDeshecha.class);
        ocupaciones.liberar(datos.trabajoId());
    }

    private void terminar(SobreDeEvento sobre) {
        DatosTrabajoTerminado datos = leer(sobre, DatosTrabajoTerminado.class);
        ocupaciones.liberar(datos.trabajoId());
        experiencia.sumarTerminado(datos.estudianteId(), datos.categoria());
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
