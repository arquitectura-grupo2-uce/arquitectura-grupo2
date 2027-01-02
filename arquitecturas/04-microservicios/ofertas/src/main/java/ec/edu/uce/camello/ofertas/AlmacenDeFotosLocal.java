package ec.edu.uce.camello.ofertas;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/** Guarda las fotos de ofertas en disco y devuelve rutas /fotos/ofertas/<archivo>. */
public class AlmacenDeFotosLocal implements AlmacenDeFotos {

    public static final String PREFIJO_PUBLICO = "/fotos/ofertas/";

    private final Path directorio;

    public AlmacenDeFotosLocal(Path directorio) {
        this.directorio = directorio;
    }

    @Override
    public String guardar(byte[] contenido, String extension) {
        String nombre = UUID.randomUUID() + "." + extension;
        try {
            Files.createDirectories(directorio);
            Files.write(directorio.resolve(nombre), contenido);
            return PREFIJO_PUBLICO + nombre;
        } catch (IOException error) {
            throw new UncheckedIOException("No se pudo guardar la foto de la oferta.", error);
        }
    }

    @Override
    public void eliminar(String fotoUrl) {
        if (fotoUrl == null || !fotoUrl.startsWith(PREFIJO_PUBLICO)) {
            return;
        }
        String nombre = fotoUrl.substring(PREFIJO_PUBLICO.length());
        if (nombre.isEmpty() || nombre.contains("/") || nombre.contains("\\")) {
            return;
        }
        try {
            Files.deleteIfExists(directorio.resolve(nombre));
        } catch (IOException ignorada) {
            // La limpieza es best effort: no debe tapar el error original.
        }
    }
}
