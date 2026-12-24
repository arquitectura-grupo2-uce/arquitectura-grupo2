package ec.edu.uce.camello.emparejamiento;

import java.time.DayOfWeek;
import java.time.LocalTime;

public record Bloque(DayOfWeek dia, LocalTime desde, LocalTime hasta) {

    public Bloque {
        if (!desde.isBefore(hasta)) {
            throw new IllegalArgumentException("La hora de inicio debe ser antes que la de fin");
        }
    }

    public boolean chocaCon(Bloque otro) {
        return dia == otro.dia
                && desde.isBefore(otro.hasta)
                && otro.desde.isBefore(hasta);
    }
}
