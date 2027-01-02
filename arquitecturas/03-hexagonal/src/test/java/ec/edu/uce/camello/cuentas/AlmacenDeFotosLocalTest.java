package ec.edu.uce.camello.cuentas;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Las fotos se guardan en disco con nombre único y se pueden eliminar sin salir del directorio. */
class AlmacenDeFotosLocalTest {

    @TempDir
    Path temporal;

    @Test
    void guardaLaFotoConNombreUnicoYEliminaSoloSuArchivo() throws Exception {
        Path directorio = temporal.resolve("fotos");
        AlmacenDeFotosLocal almacen = new AlmacenDeFotosLocal(directorio);
        byte[] contenido = "imagen-de-prueba".getBytes(StandardCharsets.UTF_8);

        String primera = almacen.guardar(contenido, "png");
        String segunda = almacen.guardar(contenido, "jpg");

        assertThat(primera).matches("/fotos/[0-9a-f\\-]{36}\\.png");
        assertThat(segunda).matches("/fotos/[0-9a-f\\-]{36}\\.jpg");
        assertThat(primera).isNotEqualTo(segunda);

        Path archivoPrimera = directorio.resolve(primera.substring("/fotos/".length()));
        assertThat(archivoPrimera).exists();
        assertThat(Files.readAllBytes(archivoPrimera)).isEqualTo(contenido);

        almacen.eliminar(primera);
        assertThat(archivoPrimera).doesNotExist();
        assertThat(directorio.resolve(segunda.substring("/fotos/".length()))).exists();
    }

    @Test
    void ignoraRutasAjenasAlAlmacen() throws Exception {
        Path directorio = temporal.resolve("fotos");
        AlmacenDeFotosLocal almacen = new AlmacenDeFotosLocal(directorio);
        Files.createDirectories(directorio);
        Path ajeno = temporal.resolve("ajeno.txt");
        Files.writeString(ajeno, "no tocar");

        almacen.eliminar(null);
        almacen.eliminar("https://otro-sitio/foto.png");
        almacen.eliminar("/fotos/../ajeno.txt");
        almacen.eliminar("/fotos/sub/ajeno.txt");

        assertThat(ajeno).exists();
    }
}
