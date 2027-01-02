package ec.edu.uce.camello;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("test")
@SpringBootTest(classes = CuentasAplicacion.class)
class CamelloApplicationTests {

    @Test
    void contextLoads() {
    }

}
