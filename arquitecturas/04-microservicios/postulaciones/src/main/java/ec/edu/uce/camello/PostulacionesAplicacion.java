package ec.edu.uce.camello;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class PostulacionesAplicacion {

    public static void main(String[] args) {
        SpringApplication.run(PostulacionesAplicacion.class, args);
    }
}
