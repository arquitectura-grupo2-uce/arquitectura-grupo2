package ec.edu.uce.camello.cuentas;

/** Guarda las fotos de perfil y devuelve la uri-reference que se guarda en la cuenta. */
public interface AlmacenDeFotos {

    String guardar(byte[] contenido, String extension);

    void eliminar(String fotoUrl);
}
