package ec.edu.uce.camello;

import java.io.IOException;
import java.io.UncheckedIOException;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import ec.edu.uce.camello.pruebas.StubHttp;

/** Simula por HTTP a Cuentas y Ofertas; Emparejamiento nunca lee sus bases. */
@SpringBootTest
@ActiveProfiles("test")
public abstract class PruebaEmparejamientoBase {

    protected static final StubHttp CUENTAS = crear();
    protected static final StubHttp OFERTAS = crear();

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            CUENTAS.close();
            OFERTAS.close();
        }));
    }

    private static StubHttp crear() {
        try {
            return new StubHttp();
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    @DynamicPropertySource
    static void apuntarClientes(DynamicPropertyRegistry registro) {
        registro.add("camello.servicios.cuentas.url", CUENTAS::url);
        registro.add("camello.servicios.ofertas.url", OFERTAS::url);
    }
}
