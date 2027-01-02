package ec.edu.uce.camello.dominio.emparejamiento;

import java.time.DayOfWeek;

/** Los días como los escribe el contrato, en el mismo orden que usa Java. */
public enum Dia {
    LUNES,
    MARTES,
    MIERCOLES,
    JUEVES,
    VIERNES,
    SABADO,
    DOMINGO;

    public DayOfWeek deLaSemana() {
        return DayOfWeek.of(ordinal() + 1);
    }
}
