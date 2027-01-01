package ec.edu.uce.pruebas;

import org.bson.Document;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;

import com.mongodb.client.MongoDatabase;

/** Limpieza compartida de las bases de prueba (PostgreSQL, MongoDB y Redis 1). */
public final class ApoyoDePruebas {

    private ApoyoDePruebas() {
    }

    public static void limpiar(
            JdbcTemplate jdbcCuentas,
            JdbcTemplate jdbcPostulaciones,
            MongoDatabase mongoOfertas,
            MongoDatabase mongoEmparejamiento,
            StringRedisTemplate redis) {
        jdbcPostulaciones.execute("""
                TRUNCATE TABLE calificacion_etiqueta, calificacion, horario_aceptado,
                               trabajo, postulacion, evento_saliente
                RESTART IDENTITY CASCADE
                """);
        jdbcCuentas.execute("TRUNCATE TABLE cuenta RESTART IDENTITY CASCADE");
        mongoOfertas.getCollection("oferta").deleteMany(new Document());
        mongoOfertas.getCollection("contador").deleteMany(new Document());
        mongoEmparejamiento.getCollection("estudiante").deleteMany(new Document());
        try (RedisConnection conexion = redis.getConnectionFactory().getConnection()) {
            conexion.serverCommands().flushDb();
        }
    }
}
