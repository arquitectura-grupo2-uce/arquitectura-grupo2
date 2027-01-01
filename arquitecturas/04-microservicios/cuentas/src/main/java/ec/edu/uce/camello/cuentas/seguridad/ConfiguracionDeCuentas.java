package ec.edu.uce.camello.cuentas.seguridad;

import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.random.RandomGenerator;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import ec.edu.uce.camello.cuentas.AlmacenDeFotos;
import ec.edu.uce.camello.cuentas.AlmacenDeFotosLocal;
import ec.edu.uce.camello.cuentas.correo.CorreoDePruebaLocal;
import ec.edu.uce.camello.cuentas.correo.EnvioDeCorreo;

@Configuration
public class ConfiguracionDeCuentas {

    @Bean
    public Clock relojDelSistema() {
        return Clock.systemUTC();
    }

    @Bean
    public RandomGenerator generadorDeAzar() {
        return new SecureRandom();
    }

    @Bean
    public TokensDeSesion tokensDeSesion(@Value("${camello.cuentas.secreto}") String secreto) {
        return new TokensDeSesion(secreto);
    }

    @Bean
    public AlmacenDeFotos almacenDeFotos(
            @Value("${camello.cuentas.directorio-fotos}") String directorio) {
        return new AlmacenDeFotosLocal(Path.of(directorio));
    }

    @Bean
    public EnvioDeCorreo envioDeCorreo(@Value("${camello.correo.archivo}") String archivo) {
        return new CorreoDePruebaLocal(Path.of(archivo));
    }
}
