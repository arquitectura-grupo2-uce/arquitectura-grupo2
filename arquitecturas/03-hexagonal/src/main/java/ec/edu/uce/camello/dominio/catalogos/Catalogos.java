package ec.edu.uce.camello.dominio.catalogos;

import java.util.List;

public record Catalogos(
        List<Carrera> carreras,
        List<Categoria> categorias,
        List<Barrio> barrios,
        List<String> tiposDeNegocio,
        List<Gusto> gustos) {

    public record Carrera(String nombre, List<String> habilidades) {
    }

    public record Categoria(String codigo, String nombre, String gusto) {
    }

    public record Barrio(String nombre, double latitud, double longitud, double kmDesdeUce) {
    }

    public record Gusto(String codigo, int aparicionesEnElJuego) {
    }
}
