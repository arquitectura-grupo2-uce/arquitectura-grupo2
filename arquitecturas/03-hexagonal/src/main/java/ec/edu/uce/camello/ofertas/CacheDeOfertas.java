package ec.edu.uce.camello.ofertas;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import ec.edu.uce.camello.dominio.ofertas.Oferta;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.json.JsonMapper;

/**
 * Caché en Redis para ofertas publicadas tal como salen de MongoDB, sin el local
 * (TTL 30 s): el nombre y barrio se enriquecen en cada lectura, así un cambio del
 * negocio no queda viejo hasta el TTL. Si Redis falla, el sistema lee de MongoDB.
 */
@Component
public class CacheDeOfertas {

    public static final String CLAVE_PUBLICADAS = "ofertas:publicadas";
    private static final Duration TTL = Duration.ofSeconds(30);
    private static final Logger registro = LoggerFactory.getLogger(CacheDeOfertas.class);

    private final StringRedisTemplate redis;
    private final JsonMapper json;
    private final JavaType tipoListaOfertas;

    public CacheDeOfertas(StringRedisTemplate redis) {
        this.redis = redis;
        this.json = JsonMapper.builder().build();
        this.tipoListaOfertas = json.getTypeFactory().constructCollectionType(List.class, Oferta.class);
    }

    public Optional<List<Oferta>> leerPublicadas() {
        try {
            String contenido = redis.opsForValue().get(CLAVE_PUBLICADAS);
            if (contenido == null || contenido.isBlank()) {
                return Optional.empty();
            }
            return Optional.of(json.readValue(contenido, tipoListaOfertas));
        } catch (RuntimeException error) {
            registro.warn("No se pudo leer la caché de ofertas; se leerá desde MongoDB", error);
            return Optional.empty();
        }
    }

    public void guardarPublicadas(List<Oferta> ofertas) {
        try {
            String contenido = json.writeValueAsString(ofertas);
            redis.opsForValue().set(CLAVE_PUBLICADAS, contenido, TTL);
        } catch (RuntimeException error) {
            registro.warn("No se pudo guardar la caché de ofertas", error);
        }
    }

    public void invalidarPublicadas() {
        try {
            redis.delete(CLAVE_PUBLICADAS);
        } catch (RuntimeException error) {
            registro.warn("No se pudo invalidar la caché de ofertas", error);
        }
    }
}
