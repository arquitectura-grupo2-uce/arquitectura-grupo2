package ec.edu.uce.camello.ofertas;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;

/** Un turno convertido en un bloque de horario para comparar si dos se pisan. */
public record Bloque(DayOfWeek dia, LocalDate fecha, LocalTime desde, LocalTime hasta) {

    public static Bloque de(Turno turno) {
        if (turno.esDeUnSoloDia()) {
            LocalDate fecha = turno.fecha();
            return new Bloque(fecha.getDayOfWeek(), fecha, turno.desde(), turno.hasta());
        }
        return new Bloque(Dia.valueOf(turno.dia()).deLaSemana(), null, turno.desde(), turno.hasta());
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
