package ec.edu.uce.camello.adaptador.entrada.web;

import java.time.LocalTime;

import org.springframework.boot.jackson.JacksonMixin;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;

import ec.edu.uce.camello.dominio.ofertas.Turno;

/** Reglas de serialización JSON de Turno fuera del dominio. */
@JacksonMixin(Turno.class)
@JsonInclude(JsonInclude.Include.NON_NULL)
public interface TurnoMixin {

    @JsonFormat(pattern = "HH:mm")
    LocalTime desde();

    @JsonFormat(pattern = "HH:mm")
    LocalTime hasta();
}
