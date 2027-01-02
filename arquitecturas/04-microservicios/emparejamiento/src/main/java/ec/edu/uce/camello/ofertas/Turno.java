package ec.edu.uce.camello.ofertas;

import java.time.LocalDate;
import java.time.LocalTime;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;

/** Un turno semanal lleva día y uno de un solo día lleva fecha. El que no aplica no se envía. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record Turno(
        String tipo,
        String dia,
        LocalDate fecha,
        @JsonFormat(pattern = "HH:mm") LocalTime desde,
        @JsonFormat(pattern = "HH:mm") LocalTime hasta) {

    public boolean esDeUnSoloDia() {
        return fecha != null;
    }
}
