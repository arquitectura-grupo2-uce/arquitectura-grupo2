package ec.edu.uce.camello.adaptador.salida.heredado;

import java.util.Optional;

import org.springframework.stereotype.Component;

import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.ConsultaDeCuentas;
import ec.edu.uce.camello.cuentas.ConsultaDeCuentasServicio;
import ec.edu.uce.camello.dominio.cuentas.PerfilDelEstudiante;

/** Adaptador temporal hasta CAM-51 para consultar perfiles desde el paquete heredado. */
@Component
public class ConsultaDeCuentasHeredada implements ConsultaDeCuentas {

    private final ConsultaDeCuentasServicio cuentas;

    public ConsultaDeCuentasHeredada(ConsultaDeCuentasServicio cuentas) {
        this.cuentas = cuentas;
    }

    @Override
    public Optional<PerfilDelEstudiante> buscarPerfil(long estudianteId) {
        return cuentas.buscarPerfil(estudianteId);
    }
}
