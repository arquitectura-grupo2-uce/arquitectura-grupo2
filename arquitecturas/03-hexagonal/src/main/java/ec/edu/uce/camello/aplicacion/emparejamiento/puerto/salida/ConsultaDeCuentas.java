package ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida;

import java.util.Optional;

import ec.edu.uce.camello.dominio.cuentas.PerfilDelEstudiante;

public interface ConsultaDeCuentas {

    Optional<PerfilDelEstudiante> buscarPerfil(long estudianteId);
}
