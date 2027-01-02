package ec.edu.uce.camello.adaptador.salida.heredado;

import org.springframework.stereotype.Component;

import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.ConsultaDeParticipantes;
import ec.edu.uce.camello.cuentas.ConsultaDeCuentasServicio;
import ec.edu.uce.camello.dominio.cuentas.DatosDelPostulante;
import ec.edu.uce.camello.dominio.cuentas.Rol;

/** Adaptador temporal hasta CAM-51 para consultar participantes desde el paquete heredado. */
@Component
public class ConsultaDeParticipantesHeredada implements ConsultaDeParticipantes {

    private final ConsultaDeCuentasServicio cuentas;

    public ConsultaDeParticipantesHeredada(ConsultaDeCuentasServicio cuentas) {
        this.cuentas = cuentas;
    }

    @Override
    public DatosDelPostulante buscarPostulante(long estudianteId) {
        return cuentas.buscarPostulante(estudianteId);
    }

    @Override
    public String buscarDireccion(long negocioId) {
        return cuentas.buscarDireccion(negocioId);
    }

    @Override
    public Rol buscarRol(long cuentaId) {
        return cuentas.buscarRol(cuentaId);
    }
}
