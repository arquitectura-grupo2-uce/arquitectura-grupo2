package ec.edu.uce.camello.cuentas;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import ec.edu.uce.camello.cuentas.dominio.ReglasDePerfilEstudiante;
import ec.edu.uce.camello.dominio.cuentas.ClaseDelEstudiante;

public interface EstudianteRepositorio {

    record PerfilGuardado(
            String carrera,
            int semestre,
            LocalDate fechaNacimiento,
            String sector,
            List<String> habilidades,
            List<ClaseDelEstudiante> clases,
            List<String> elecciones) {
    }

    Optional<PerfilGuardado> buscarPerfil(long estudianteId);

    void guardarPerfil(long estudianteId, ReglasDePerfilEstudiante.PerfilValidado perfil);
}
