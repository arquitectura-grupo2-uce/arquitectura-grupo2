package ec.edu.uce.camello.dominio.postulaciones;

import java.math.BigDecimal;
import java.util.List;

import ec.edu.uce.camello.dominio.cuentas.Nota;

/** Lo que ve el empleador. No incluye correo, sector, horario ni fecha de nacimiento. */
public record Postulante(
        long id,
        String nombre,
        String carrera,
        int semestre,
        String fotoUrl,
        List<String> habilidades,
        Nota nota,
        List<TrabajoTerminado> historial) {

    public record TrabajoTerminado(String titulo, BigDecimal nota) {
    }
}
