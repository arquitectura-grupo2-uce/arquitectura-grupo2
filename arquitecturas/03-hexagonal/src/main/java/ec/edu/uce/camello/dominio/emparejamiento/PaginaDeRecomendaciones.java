package ec.edu.uce.camello.dominio.emparejamiento;

import java.util.List;

public record PaginaDeRecomendaciones(int pagina, int tamano, int total, List<Recomendacion> elementos) {

    public static PaginaDeRecomendaciones cortar(List<Recomendacion> todas, int pagina, int tamano) {
        List<Recomendacion> elementos = todas.stream()
                .skip((long) pagina * tamano)
                .limit(tamano)
                .toList();
        return new PaginaDeRecomendaciones(pagina, tamano, todas.size(), elementos);
    }
}
