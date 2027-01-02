package ec.edu.uce.camello.dominio.emparejamiento;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;

public record Bloque(DayOfWeek dia, LocalDate fecha, LocalTime desde, LocalTime hasta) {

    public Bloque {
        if (!desde.isBefore(hasta)) {
            throw new IllegalArgumentException("La hora de inicio debe ser antes que la de fin");
        }
        if (fecha != null && fecha.getDayOfWeek() != dia) {
            throw new IllegalArgumentException("La fecha no cae en ese día de la semana");
        }
    }

    public Bloque(DayOfWeek dia, LocalTime desde, LocalTime hasta) {
        this(dia, null, desde, hasta);
    }

    public Bloque(LocalDate fecha, LocalTime desde, LocalTime hasta) {
        this(fecha.getDayOfWeek(), fecha, desde, hasta);
    }

    public boolean chocaCon(Bloque otro) {
        return esElMismoDia(otro)
                && desde.isBefore(otro.hasta)
                && otro.desde.isBefore(hasta);
    }

    private boolean esElMismoDia(Bloque otro) {
        if (fecha != null && otro.fecha != null) {
            return fecha.equals(otro.fecha);
        }
        return dia == otro.dia;
    }
}
