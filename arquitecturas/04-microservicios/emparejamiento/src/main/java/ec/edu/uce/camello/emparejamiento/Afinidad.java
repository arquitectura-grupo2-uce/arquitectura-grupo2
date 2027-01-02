package ec.edu.uce.camello.emparejamiento;

import com.fasterxml.jackson.annotation.JsonProperty;

public record Afinidad(int habilidades, int experiencia, int cercania, int gustos) {

    @JsonProperty
    public int total() {
        return habilidades + experiencia + cercania + gustos;
    }
}
