package ec.edu.uce.camello.dominio.ofertas;

import java.time.LocalDate;
import java.time.LocalTime;

/** Un turno semanal lleva día y uno de un solo día lleva fecha. El que no aplica no se envía. */
public record Turno(
        String tipo,
        String dia,
        LocalDate fecha,
        LocalTime desde,
        LocalTime hasta) {

    public boolean esDeUnSoloDia() {
        return fecha != null;
    }
}
