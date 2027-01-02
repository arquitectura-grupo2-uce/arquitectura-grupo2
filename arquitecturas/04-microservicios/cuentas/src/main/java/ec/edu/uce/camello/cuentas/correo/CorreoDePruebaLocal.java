package ec.edu.uce.camello.cuentas.correo;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Bandeja local de prueba: escribe cada correo en un archivo de texto y en el registro
 * de la aplicación, sin salir a internet.
 */
public class CorreoDePruebaLocal implements EnvioDeCorreo {

    private static final Logger registro = LoggerFactory.getLogger(CorreoDePruebaLocal.class);

    private final Path archivo;

    public CorreoDePruebaLocal(Path archivo) {
        this.archivo = archivo;
    }

    @Override
    public synchronized void enviar(MensajeDeCorreo mensaje) {
        String bloque = """
                ===== %s =====
                Para: %s
                Asunto: %s

                %s

                """.formatted(Instant.now(), mensaje.para(), mensaje.asunto(), mensaje.cuerpo());
        try {
            Path padre = archivo.toAbsolutePath().getParent();
            if (padre != null) {
                Files.createDirectories(padre);
            }
            Files.writeString(archivo, bloque, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException error) {
            throw new UncheckedIOException("No se pudo guardar el correo de prueba en " + archivo, error);
        }
        registro.info("Correo de prueba para {}\nAsunto: {}\n{}\nGuardado en {}",
                mensaje.para(), mensaje.asunto(), mensaje.cuerpo(), archivo.toAbsolutePath());
    }
}
