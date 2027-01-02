package ec.edu.uce.camello.adaptador.entrada.web;

import org.springframework.boot.jackson.JacksonMixin;

import com.fasterxml.jackson.annotation.JsonProperty;

import ec.edu.uce.camello.dominio.emparejamiento.Afinidad;

/** Reglas de serialización JSON de Afinidad fuera del dominio. */
@JacksonMixin(Afinidad.class)
public interface AfinidadMixin {

    @JsonProperty
    int total();
}
