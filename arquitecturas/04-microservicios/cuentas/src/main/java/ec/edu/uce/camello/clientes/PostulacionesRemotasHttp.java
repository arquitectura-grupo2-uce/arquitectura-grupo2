package ec.edu.uce.camello.clientes;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import ec.edu.uce.camello.cuentas.Nota;
import ec.edu.uce.camello.cuentas.NotaDelNegocio;

/**
 * Cliente HTTP hacia Postulaciones para notas e historial.
 * Si Postulaciones no responde, devuelve la última nota y cantidad conocidas,
 * guardadas en su propia tabla (o nota vacía y 0 si nunca las tuvo), para que
 * el perfil se siga viendo igual y nunca se devuelva un 503 por esto.
 */
@Component
public class PostulacionesRemotasHttp implements PostulacionesRemotas {

    private static final String ESTUDIANTE = "ESTUDIANTE";
    private static final String NEGOCIO = "NEGOCIO";

    private final RestClient restClient;
    private final JdbcTemplate jdbcTemplate;

    public PostulacionesRemotasHttp(
            @Value("${camello.servicios.postulaciones.url}") String url,
            @Value("${camello.servicios.tiempo-conexion-ms:1500}") long tiempoConexionMs,
            @Value("${camello.servicios.tiempo-lectura-ms:3000}") long tiempoLecturaMs,
            JdbcTemplate jdbcTemplate) {
        SimpleClientHttpRequestFactory peticiones = new SimpleClientHttpRequestFactory();
        peticiones.setConnectTimeout(Duration.ofMillis(tiempoConexionMs));
        peticiones.setReadTimeout(Duration.ofMillis(tiempoLecturaMs));
        this.restClient = RestClient.builder()
                .baseUrl(ErroresHttp.sinBarraFinal(url))
                .requestFactory(peticiones)
                .build();
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Nota notaDelEstudiante(long estudianteId) {
        try {
            Nota nota = restClient.get()
                    .uri("/v1/interno/notas/estudiantes/{id}", estudianteId)
                    .retrieve()
                    .body(Nota.class);
            if (nota != null) {
                guardarConocida(ESTUDIANTE, estudianteId, nota.promedio(), nota.cantidad());
                return nota;
            }
        } catch (RestClientException error) {
            // Postulaciones no responde: el perfil se ve igual con lo último conocido.
        }
        return notaConocida(ESTUDIANTE, estudianteId).orElse(new Nota(null, 0));
    }

    @Override
    public NotaDelNegocio notaDelNegocio(long negocioId) {
        try {
            NotaDelNegocio nota = restClient.get()
                    .uri("/v1/interno/notas/negocios/{id}", negocioId)
                    .retrieve()
                    .body(NotaDelNegocio.class);
            if (nota != null) {
                guardarConocida(NEGOCIO, negocioId, nota.promedio(), nota.cantidad());
                return nota;
            }
        } catch (RestClientException error) {
            // Postulaciones no responde: el perfil se ve igual con lo último conocido.
        }
        return notaConocida(NEGOCIO, negocioId)
                .map(nota -> new NotaDelNegocio(nota.promedio(), nota.cantidad()))
                .orElse(new NotaDelNegocio(null, 0));
    }

    @Override
    public int estudiantesQueTrabajaron(long negocioId) {
        try {
            Cantidad respuesta = restClient.get()
                    .uri("/v1/interno/negocios/{id}/estudiantes-que-trabajaron", negocioId)
                    .retrieve()
                    .body(Cantidad.class);
            if (respuesta != null) {
                guardarTrabajadores(negocioId, respuesta.cantidad());
                return respuesta.cantidad();
            }
        } catch (RestClientException error) {
            // Postulaciones no responde: usa el último total conocido o 0.
        }
        return trabajadoresConocidos(negocioId).orElse(0);
    }

    private void guardarConocida(String tipo, long id, BigDecimal promedio, int cantidad) {
        jdbcTemplate.update("""
                INSERT INTO nota_conocida (tipo, id, promedio, cantidad, actualizada_en)
                VALUES (?, ?, ?, ?, now())
                ON CONFLICT DO NOTHING
                """, tipo, id, promedio, cantidad);
        jdbcTemplate.update("""
                UPDATE nota_conocida
                SET promedio = ?, cantidad = ?, actualizada_en = now()
                WHERE tipo = ? AND id = ?
                """, promedio, cantidad, tipo, id);
    }

    private void guardarTrabajadores(long negocioId, int cantidad) {
        jdbcTemplate.update("""
                INSERT INTO nota_conocida (tipo, id, promedio, cantidad, estudiantes_que_trabajaron, actualizada_en)
                VALUES (?, ?, NULL, 0, ?, now())
                ON CONFLICT DO NOTHING
                """, NEGOCIO, negocioId, cantidad);
        jdbcTemplate.update("""
                UPDATE nota_conocida
                SET estudiantes_que_trabajaron = ?, actualizada_en = now()
                WHERE tipo = ? AND id = ?
                """, cantidad, NEGOCIO, negocioId);
    }

    private Optional<Nota> notaConocida(String tipo, long id) {
        return jdbcTemplate.query("""
                SELECT promedio, cantidad
                FROM nota_conocida
                WHERE tipo = ? AND id = ?
                """, (fila, numero) -> new Nota(fila.getBigDecimal("promedio"),
                        fila.getInt("cantidad")), tipo, id).stream().findFirst();
    }

    private Optional<Integer> trabajadoresConocidos(long negocioId) {
        return jdbcTemplate.queryForList("""
                SELECT estudiantes_que_trabajaron
                FROM nota_conocida
                WHERE tipo = ? AND id = ?
                """, Integer.class, NEGOCIO, negocioId).stream().findFirst();
    }

    record Cantidad(int cantidad) {
    }
}
