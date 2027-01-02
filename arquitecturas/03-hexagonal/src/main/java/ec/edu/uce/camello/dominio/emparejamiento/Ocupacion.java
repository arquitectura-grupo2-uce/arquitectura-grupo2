package ec.edu.uce.camello.dominio.emparejamiento;

public record Ocupacion(TipoDeOcupacion tipo, String nombre, Bloque bloque) {

    public Ocupacion {
        if (tipo == TipoDeOcupacion.CLASE && (nombre == null || nombre.isBlank())) {
            nombre = "tu clase";
        }
    }
}
