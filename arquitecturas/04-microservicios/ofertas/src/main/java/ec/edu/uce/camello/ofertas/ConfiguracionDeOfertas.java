package ec.edu.uce.camello.ofertas;

import java.nio.file.Path;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ConfiguracionDeOfertas {

    @Bean
    public AlmacenDeFotos almacenDeFotos(
            @Value("${camello.ofertas.directorio-fotos:fotos}") String directorio) {
        return new AlmacenDeFotosLocal(Path.of(directorio));
    }
}
