package ec.edu.uce.camello.compartido;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Puntaje de afinidad que calcula Emparejamiento y que Postulaciones guarda con la postulación. */
public record Afinidad(int habilidades, int experiencia, int cercania, int gustos) {

    @JsonProperty
    public int total() {
        return habilidades + experiencia + cercania + gustos;
    }
}
