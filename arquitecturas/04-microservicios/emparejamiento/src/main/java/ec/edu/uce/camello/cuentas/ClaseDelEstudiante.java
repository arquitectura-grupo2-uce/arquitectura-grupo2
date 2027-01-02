package ec.edu.uce.camello.cuentas;

import java.time.LocalTime;

public record ClaseDelEstudiante(String dia, LocalTime desde, LocalTime hasta, String materia) {
}
