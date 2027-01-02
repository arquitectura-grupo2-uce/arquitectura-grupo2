package ec.edu.uce.camello.ofertas;

/** Guarda las fotos de ofertas y devuelve la uri-reference que se guarda en la oferta. */
public interface AlmacenDeFotos {

    String guardar(byte[] contenido, String extension);

    void eliminar(String fotoUrl);
}
