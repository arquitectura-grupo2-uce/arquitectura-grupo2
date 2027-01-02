package ec.edu.uce.camello;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import ec.edu.uce.camello.eventos.Mensajeria;
import ec.edu.uce.camello.pruebas.StubHttp;
import ec.edu.uce.camello.pruebas.StubHttp.Respuesta;

/**
 * Simula por HTTP a Cuentas, Ofertas y Emparejamiento, y sustituye RabbitMQ por
 * una mensajería de prueba. Postulaciones nunca lee las bases de los demás.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(PruebaPostulacionesBase.ConfiguracionDePrueba.class)
public abstract class PruebaPostulacionesBase {

    protected static final StubHttp CUENTAS = crear();
    protected static final StubHttp OFERTAS = crear();
    protected static final StubHttp EMPAREJAMIENTO = crear();

    protected static final long DANI = 10;
    protected static final long ANA = 11;
    protected static final long SIN_PERFIL = 12;
    protected static final long NEGOCIO = 70;
    protected static final long OTRO_NEGOCIO = 71;

    protected static final long OFERTA_CAFE = 200;
    protected static final long OFERTA_SOPORTE = 201;
    protected static final long OFERTA_UN_DIA = 202;
    protected static final long OFERTA_CERRADA = 203;
    protected static final long OFERTA_CAFE_OTRA = 204;

    protected static final String OFERTA_CAFE_JSON = """
            {
              "id": 200, "estado": "PUBLICADA", "negocioId": 70,
              "nombreNegocio": "Cafetería Central", "barrio": "La Gasca",
              "titulo": "Página web de la cafetería",
              "descripcion": "Hacer la página del local.",
              "tareas": ["Diseñar la página"],
              "categoria": "PAGINAS_WEB",
              "habilidades": ["Páginas web"],
              "turno": {"tipo": "SEMANAL", "dia": "MARTES", "desde": "14:00", "hasta": "18:00"},
              "pagoPorDia": 15.0, "pagoMensualEstimado": 60.0, "formaDePago": "Semanal",
              "fotoUrl": "/fotos/cafeteria.png", "publicadaEn": "2026-12-20T15:00:00Z"
            }
            """;

    protected static final String OFERTA_SOPORTE_JSON = """
            {
              "id": 201, "estado": "PUBLICADA", "negocioId": 70,
              "nombreNegocio": "Cafetería Central", "barrio": "La Gasca",
              "titulo": "Soporte técnico en la cafetería",
              "descripcion": "Mantener las computadoras del local.",
              "tareas": ["Revisar equipos"],
              "categoria": "SOPORTE_TECNICO",
              "habilidades": ["Computadoras"],
              "turno": {"tipo": "SEMANAL", "dia": "LUNES", "desde": "14:00", "hasta": "18:00"},
              "pagoPorDia": 15.0, "pagoMensualEstimado": 60.0, "formaDePago": "Semanal",
              "fotoUrl": "/fotos/cafeteria.png", "publicadaEn": "2026-12-20T15:00:00Z"
            }
            """;

    protected static final String OFERTA_UN_DIA_JSON = """
            {
              "id": 202, "estado": "PUBLICADA", "negocioId": 70,
              "nombreNegocio": "Cafetería Central", "barrio": "La Gasca",
              "titulo": "Inventario de fin de año",
              "descripcion": "Contar y ordenar el inventario.",
              "tareas": ["Contar productos"],
              "categoria": "INVENTARIO",
              "habilidades": ["Excel"],
              "turno": {"tipo": "UNICO", "fecha": "2026-12-30", "desde": "08:00", "hasta": "12:00"},
              "pagoPorDia": 15.0, "pagoMensualEstimado": null, "formaDePago": "Efectivo",
              "fotoUrl": "/fotos/cafeteria.png", "publicadaEn": "2026-12-20T15:00:00Z"
            }
            """;

    protected static final String OFERTA_CERRADA_JSON = """
            {
              "id": 203, "estado": "CERRADA", "negocioId": 70,
              "nombreNegocio": "Cafetería Central", "barrio": "La Gasca",
              "titulo": "Oferta ya cerrada",
              "descripcion": "Ya eligieron a otra persona.",
              "tareas": ["Atender"],
              "categoria": "ATENCION",
              "habilidades": ["Atención al público"],
              "turno": {"tipo": "SEMANAL", "dia": "MIERCOLES", "desde": "10:00", "hasta": "12:00"},
              "pagoPorDia": 12.0, "pagoMensualEstimado": 48.0, "formaDePago": "Semanal",
              "fotoUrl": "/fotos/cafeteria.png", "publicadaEn": "2026-12-20T15:00:00Z"
            }
            """;

    protected static final String OFERTA_CAFE_OTRA_JSON = """
            {
              "id": 204, "estado": "PUBLICADA", "negocioId": 71,
              "nombreNegocio": "Panadería del Parque", "barrio": "La Floresta",
              "titulo": "Atención en la panadería",
              "descripcion": "Atender el mostrador por la tarde.",
              "tareas": ["Atender el mostrador"],
              "categoria": "ATENCION_AL_PUBLICO",
              "habilidades": ["Atención al público"],
              "turno": {"tipo": "SEMANAL", "dia": "MARTES", "desde": "14:00", "hasta": "18:00"},
              "pagoPorDia": 15.0, "pagoMensualEstimado": 60.0, "formaDePago": "Semanal",
              "fotoUrl": "/fotos/panaderia.png", "publicadaEn": "2026-12-20T15:00:00Z"
            }
            """;

    protected static final String DANI_JSON = """
            {
              "id": 10, "nombre": "Dani Paredes", "carrera": "Sistemas de Información",
              "semestre": 7, "fotoUrl": "/fotos/prueba.png",
              "habilidades": ["Computadoras", "Páginas web", "Excel", "Bases de datos"]
            }
            """;

    protected static final String ANA_JSON = """
            {
              "id": 11, "nombre": "Ana Vaca", "carrera": "Sistemas de Información",
              "semestre": 5, "fotoUrl": "/fotos/ana.png",
              "habilidades": ["Audio", "Redes"]
            }
            """;

    private static final Map<Long, String> OFERTAS_JSON = Map.of(
            OFERTA_CAFE, OFERTA_CAFE_JSON,
            OFERTA_SOPORTE, OFERTA_SOPORTE_JSON,
            OFERTA_UN_DIA, OFERTA_UN_DIA_JSON,
            OFERTA_CERRADA, OFERTA_CERRADA_JSON,
            OFERTA_CAFE_OTRA, OFERTA_CAFE_OTRA_JSON);

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            CUENTAS.close();
            OFERTAS.close();
            EMPAREJAMIENTO.close();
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
        registro.add("camello.servicios.emparejamiento.url", EMPAREJAMIENTO::url);
    }

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    @Autowired
    protected MensajeriaDePrueba mensajeria;

    @Autowired
    private ec.edu.uce.camello.cuentas.seguridad.TokensDeSesion tokens;

    /** Cabecera Authorization válida para una cuenta con ese rol. */
    protected String sesion(long cuentaId, ec.edu.uce.camello.cuentas.dominio.Rol rol) {
        return "Bearer " + tokens.emitirAcceso(cuentaId, cuentaId + 1000, rol, java.time.Instant.now()).token();
    }

    @org.junit.jupiter.api.BeforeEach
    void limpiarBaseYStubsBase() {
        jdbcTemplate.update("DELETE FROM evento_saliente");
        jdbcTemplate.update("DELETE FROM calificacion_etiqueta");
        jdbcTemplate.update("DELETE FROM calificacion");
        jdbcTemplate.update("DELETE FROM horario_aceptado");
        jdbcTemplate.update("DELETE FROM trabajo");
        jdbcTemplate.update("DELETE FROM oferta_aceptada");
        jdbcTemplate.update("DELETE FROM postulacion");

        CUENTAS.limpiar();
        OFERTAS.limpiar();
        EMPAREJAMIENTO.limpiar();
        mensajeria.limpiar();

        CUENTAS.responder("/v1/interno/estudiantes/10/postulante", DANI_JSON);
        CUENTAS.responder("/v1/interno/estudiantes/11/postulante", ANA_JSON);
        CUENTAS.responder("/v1/interno/negocios/70/direccion", "{\"direccion\":\"Calle de Prueba N12-34\"}");
        CUENTAS.responder("/v1/interno/negocios/71/direccion", "{\"direccion\":\"Av. América N20-10\"}");
        CUENTAS.responder("/v1/interno/cuentas/10/rol", "{\"rol\":\"ESTUDIANTE\"}");
        CUENTAS.responder("/v1/interno/cuentas/70/rol", "{\"rol\":\"EMPLEADOR\"}");
        CUENTAS.responder("/v1/interno/cuentas/71/rol", "{\"rol\":\"EMPLEADOR\"}");

        OFERTAS.responder("/v1/interno/ofertas/200", OFERTA_CAFE_JSON);
        OFERTAS.responder("/v1/interno/ofertas/201", OFERTA_SOPORTE_JSON);
        OFERTAS.responder("/v1/interno/ofertas/202", OFERTA_UN_DIA_JSON);
        OFERTAS.responder("/v1/interno/ofertas/203", OFERTA_CERRADA_JSON);
        OFERTAS.responder("/v1/interno/ofertas/204", OFERTA_CAFE_OTRA_JSON);
        OFERTAS.responder("/v1/interno/negocios/70/ofertas/ids", "[200, 201, 202, 203]");
        OFERTAS.responder("/v1/interno/negocios/71/ofertas/ids", "[204]");
        OFERTAS.responderDinamico("/v1/interno/ofertas", consulta -> {
            if (consulta == null || !consulta.startsWith("ids=")) {
                return Respuesta.error(404, "NO_EXISTE", "No encontramos lo que buscas.");
            }
            StringBuilder lista = new StringBuilder("[");
            for (String id : consulta.substring("ids=".length()).split(",")) {
                String oferta = OFERTAS_JSON.get(Long.parseLong(id.trim()));
                if (oferta != null) {
                    if (lista.length() > 1) {
                        lista.append(',');
                    }
                    lista.append(oferta);
                }
            }
            return Respuesta.ok(lista.append(']').toString());
        });

        evaluacion(DANI, OFERTA_CAFE, 40, 21, 14, 6, false, null);
        evaluacion(DANI, OFERTA_SOPORTE, 35, 18, 12, 5, false, null);
        evaluacion(DANI, OFERTA_UN_DIA, 30, 12, 6, 4, true, "Programación Web");
        evaluacion(DANI, OFERTA_CERRADA, 30, 12, 6, 4, false, null);
        evaluacion(DANI, OFERTA_CAFE_OTRA, 38, 20, 13, 5, false, null);
        evaluacion(ANA, OFERTA_CAFE, 30, 14, 10, 6, false, null);
        evaluacion(ANA, OFERTA_SOPORTE, 25, 14, 10, 6, false, null);
        EMPAREJAMIENTO.responder("/v1/interno/emparejamiento/evaluaciones?estudianteId=12&ofertaId=200",
                409, "{\"codigo\":\"PERFIL_INCOMPLETO\",\"detail\":\"Completa tu perfil para seguir.\"}");
    }

    protected static void evaluacion(
            long estudianteId,
            long ofertaId,
            int habilidades,
            int experiencia,
            int cercania,
            int gustos,
            boolean choca,
            String conQuienChoca) {
        EMPAREJAMIENTO.responder(
                "/v1/interno/emparejamiento/evaluaciones?estudianteId=" + estudianteId
                        + "&ofertaId=" + ofertaId,
                evaluacionComoTexto(
                        estudianteId, ofertaId, habilidades, experiencia, cercania, gustos,
                        choca, conQuienChoca));
    }

    private static String evaluacionComoTexto(
            long estudianteId,
            long ofertaId,
            int habilidades,
            int experiencia,
            int cercania,
            int gustos,
            boolean choca,
            String conQuienChoca) {
        String choque = choca
                ? "{\"tipo\":\"CLASE\",\"con\":\"" + conQuienChoca + "\"}"
                : "null";
        return "{\"estudianteId\":" + estudianteId
                + ",\"ofertaId\":" + ofertaId
                + ",\"choca\":" + choca
                + ",\"choque\":" + choque
                + ",\"afinidad\":{\"habilidades\":" + habilidades
                + ",\"experiencia\":" + experiencia
                + ",\"cercania\":" + cercania
                + ",\"gustos\":" + gustos + "}}";
    }

    @TestConfiguration
    static class ConfiguracionDePrueba {

        @Bean
        MensajeriaDePrueba mensajeriaDePrueba() {
            return new MensajeriaDePrueba();
        }
    }

    /** Sustituye a RabbitMQ: guarda lo que se publica y puede simular que el broker está caído. */
    public static class MensajeriaDePrueba implements Mensajeria {

        private final List<Envio> envios = new CopyOnWriteArrayList<>();
        private volatile boolean caido;

        @Override
        public void publicar(String exchange, String routingKey, String cuerpo) {
            if (caido) {
                throw new IllegalStateException("RabbitMQ no responde");
            }
            envios.add(new Envio(exchange, routingKey, cuerpo));
        }

        public List<Envio> envios() {
            return List.copyOf(envios);
        }

        public void simularCaida(boolean caido) {
            this.caido = caido;
        }

        public void limpiar() {
            envios.clear();
            caido = false;
        }

        public record Envio(String exchange, String routingKey, String cuerpo) {
        }
    }
}
