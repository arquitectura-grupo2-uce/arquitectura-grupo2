package ec.edu.uce.camello.ofertas;

import java.util.List;

import ec.edu.uce.camello.dominio.ofertas.Oferta;

public record PaginaDeOfertas(int pagina, int tamano, int total, List<Oferta> elementos) {
}
