package ec.edu.uce.camello.dominio.emparejamiento;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public record Semana(List<Ocupacion> ocupaciones) {

    public Optional<Ocupacion> primerChoqueCon(Bloque oferta) {
        return ocupaciones.stream()
                .filter(ocupacion -> ocupacion.bloque().chocaCon(oferta))
                .min(Comparator.comparing(ocupacion -> ocupacion.bloque().desde()));
    }
}
