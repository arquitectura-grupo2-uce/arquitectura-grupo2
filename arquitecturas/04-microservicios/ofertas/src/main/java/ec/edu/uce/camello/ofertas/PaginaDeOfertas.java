package ec.edu.uce.camello.ofertas;

import java.util.List;

public record PaginaDeOfertas(int pagina, int tamano, int total, List<Oferta> elementos) {
}
