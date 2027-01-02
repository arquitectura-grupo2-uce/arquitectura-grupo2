package ec.edu.uce.camello.cuentas.correo;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** El correo de prueba local escribe cada mensaje en la bandeja configurada, sin red. */
class CorreoDePruebaLocalTest {

    @TempDir
    Path temporal;

    @Test
    void escribeLosCorreosEnLaBandejaLocalYLosAcumula() throws Exception {
        Path bandeja = temporal.resolve("correo-local").resolve("bandeja.log");
        CorreoDePruebaLocal correo = new CorreoDePruebaLocal(bandeja);

        correo.enviar(new MensajeDeCorreo("ana@uce.edu.ec", "Tu código de ingreso a Camello",
                "Tu código para entrar a Camello es 1234. Vence en 10 minutos."));
        correo.enviar(new MensajeDeCorreo("luis@ejemplo.com", "Tu código de ingreso a Camello",
                "Tu código para entrar a Camello es 9876. Vence en 10 minutos."));

        assertThat(bandeja).exists();
        String contenido = Files.readString(bandeja, StandardCharsets.UTF_8);
        assertThat(contenido)
                .contains("Para: ana@uce.edu.ec")
                .contains("Asunto: Tu código de ingreso a Camello")
                .contains("Tu código para entrar a Camello es 1234. Vence en 10 minutos.")
                .contains("Para: luis@ejemplo.com")
                .contains("Tu código para entrar a Camello es 9876. Vence en 10 minutos.");
        assertThat(contenido.split("=====", -1).length).isGreaterThanOrEqualTo(5);
    }
}
