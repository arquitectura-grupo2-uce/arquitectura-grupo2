package ec.edu.uce.camello.cuentas.seguridad;

import java.nio.file.Path;
import java.time.Clock;
import java.util.Arrays;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class ConfiguracionSeguridad {

    @Bean
    public Clock relojDelSistema() {
        return Clock.systemUTC();
    }

    @Bean
    public TokensDeSesion tokensDeSesion(@Value("${camello.cuentas.secreto}") String secreto) {
        return new TokensDeSesion(secreto);
    }

    @Bean
    public WebMvcConfigurer seguridadDeOfertas(
            TokensDeSesion tokens,
            Clock reloj,
            @Value("${camello.web.origenes}") String origenesPermitidos,
            @Value("${camello.ofertas.directorio-fotos:fotos}") String directorioFotos) {
        AutenticacionInterceptor autenticacion = new AutenticacionInterceptor(tokens, reloj);
        SesionActualArgumentResolver sesionActual = new SesionActualArgumentResolver();
        String[] origenes = Arrays.stream(origenesPermitidos.split(","))
                .map(String::trim)
                .filter(origen -> !origen.isEmpty())
                .toArray(String[]::new);
        return new WebMvcConfigurer() {
            @Override
            public void addInterceptors(InterceptorRegistry registro) {
                registro.addInterceptor(autenticacion)
                        .excludePathPatterns("/actuator/**");
            }

            @Override
            public void addResourceHandlers(ResourceHandlerRegistry registro) {
                String rutaFotos = Path.of(directorioFotos).toAbsolutePath().normalize().toUri().toString();
                String ubicacionFotos = rutaFotos.endsWith("/") ? rutaFotos : rutaFotos + "/";
                registro.addResourceHandler("/fotos/ofertas/**").addResourceLocations(ubicacionFotos);
            }

            @Override
            public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvedores) {
                resolvedores.add(sesionActual);
            }

            @Override
            public void addCorsMappings(CorsRegistry registro) {
                registro.addMapping("/**")
                        .allowedOrigins(origenes)
                        .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                        .allowedHeaders("Authorization", "Content-Type")
                        .maxAge(3600);
            }
        };
    }
}
