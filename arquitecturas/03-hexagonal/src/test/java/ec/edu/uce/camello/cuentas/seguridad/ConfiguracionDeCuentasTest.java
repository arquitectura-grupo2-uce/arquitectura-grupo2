package ec.edu.uce.camello.cuentas.seguridad;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.io.ClassPathResource;

/** La clave de sesiones no puede tener un valor por defecto escrito en el repositorio. */
class ConfiguracionDeCuentasTest {

    @Test
    void elSecretoDeSesionesEsObligatorio() throws Exception {
        var fuentes = new YamlPropertySourceLoader()
                .load("application", new ClassPathResource("application.yaml"));

        assertThat(fuentes).isNotEmpty();
        assertThat(fuentes.getFirst().getProperty("camello.cuentas.secreto"))
                .isEqualTo("${CUENTAS_SECRETO}");
    }
}
