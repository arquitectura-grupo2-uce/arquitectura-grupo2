package ec.edu.uce.camello.dominio.cuentas;

import java.time.LocalTime;

public record ClaseDelEstudiante(String dia, LocalTime desde, LocalTime hasta, String materia) {
}
