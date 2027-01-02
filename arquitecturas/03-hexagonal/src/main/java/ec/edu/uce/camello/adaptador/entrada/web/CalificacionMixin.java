package ec.edu.uce.camello.adaptador.entrada.web;

import org.springframework.boot.jackson.JacksonMixin;

import com.fasterxml.jackson.annotation.JsonInclude;

import ec.edu.uce.camello.dominio.postulaciones.Calificacion;

/** Reglas de serialización JSON de Calificacion fuera del dominio. */
@JacksonMixin(Calificacion.class)
@JsonInclude(JsonInclude.Include.NON_NULL)
public interface CalificacionMixin {
}
