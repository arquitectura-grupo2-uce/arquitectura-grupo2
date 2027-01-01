package ec.edu.uce.camello.configuracion;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.bson.BsonArray;
import org.bson.BsonDocument;
import org.bson.BsonValue;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;

import com.mongodb.MongoClientSettings;
import com.mongodb.MongoCommandException;
import com.mongodb.MongoCredential;
import com.mongodb.MongoSocketException;
import com.mongodb.MongoTimeoutException;
import com.mongodb.ServerAddress;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoDatabase;

/** Dos conexiones MongoDB con credenciales propias por módulo y tiempos de espera cortos en peticiones. */
@Configuration
public class ConfiguracionDeMongo {

    private static final int ESPERA_PETICION_MS = 2_000;
    private static final Duration ESPERA_ARRANQUE = Duration.ofSeconds(30);
    private static final Duration PAUSA_REINTENTO = Duration.ofMillis(500);

    @Bean(destroyMethod = "close")
    public MongoClient mongoClienteOfertas(
            @Value("${camello.datos.mongo.host}") String host,
            @Value("${camello.datos.mongo.puerto}") int puerto,
            @Value("${camello.datos.mongo.ofertas.usuario}") String usuario,
            @Value("${camello.datos.mongo.ofertas.auth-base}") String authBase,
            @Value("${camello.datos.mongo.ofertas.clave}") String clave) {
        return crearCliente(host, puerto, usuario, authBase, clave);
    }

    @Bean("mongoOfertas")
    public MongoDatabase mongoOfertas(
            @Qualifier("mongoClienteOfertas") MongoClient cliente,
            @Value("${camello.datos.mongo.ofertas.base}") String base) {
        MongoDatabase db = cliente.getDatabase(base);
        aplicarEsquema(db, "db/mongo/ofertas.json");
        return db;
    }

    @Bean(destroyMethod = "close")
    public MongoClient mongoClienteEmparejamiento(
            @Value("${camello.datos.mongo.host}") String host,
            @Value("${camello.datos.mongo.puerto}") int puerto,
            @Value("${camello.datos.mongo.emparejamiento.usuario}") String usuario,
            @Value("${camello.datos.mongo.emparejamiento.auth-base}") String authBase,
            @Value("${camello.datos.mongo.emparejamiento.clave}") String clave) {
        return crearCliente(host, puerto, usuario, authBase, clave);
    }

    @Bean("mongoEmparejamiento")
    public MongoDatabase mongoEmparejamiento(
            @Qualifier("mongoClienteEmparejamiento") MongoClient cliente,
            @Value("${camello.datos.mongo.emparejamiento.base}") String base) {
        MongoDatabase db = cliente.getDatabase(base);
        aplicarEsquema(db, "db/mongo/emparejamiento.json");
        return db;
    }

    public static void aplicarEsquema(MongoDatabase db, String rutaClasspath) {
        aplicarEsquema(db, rutaClasspath, ESPERA_ARRANQUE, PAUSA_REINTENTO);
    }

    /** Al arrancar tolera demoras de conexión o selección de servidor hasta 30 s sin reintentar errores lógicos. */
    static void aplicarEsquema(
            MongoDatabase db, String rutaClasspath, Duration esperaMaxima, Duration pausa) {
        long limiteNanos = System.nanoTime() + esperaMaxima.toNanos();
        while (true) {
            try {
                aplicarEsquemaUnaVez(db, rutaClasspath);
                return;
            } catch (MongoTimeoutException | MongoSocketException error) {
                if (System.nanoTime() >= limiteNanos) {
                    throw error;
                }
                esperar(pausa, error);
            }
        }
    }

    private static void aplicarEsquemaUnaVez(MongoDatabase db, String rutaClasspath) {
        String contenido;
        try {
            contenido = new ClassPathResource(rutaClasspath)
                    .getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException error) {
            throw new UncheckedIOException("No se pudo leer el esquema Mongo: " + rutaClasspath, error);
        }
        BsonArray comandos = BsonArray.parse(contenido);
        for (BsonValue elemento : comandos) {
            BsonDocument comando = elemento.asDocument();
            try {
                db.runCommand(comando);
            } catch (MongoCommandException error) {
                if (error.getErrorCode() == 48 && comando.containsKey("create")) {
                    BsonDocument collMod = new BsonDocument();
                    collMod.put("collMod", comando.get("create"));
                    if (comando.containsKey("validator")) {
                        collMod.put("validator", comando.get("validator"));
                    }
                    if (comando.containsKey("validationLevel")) {
                        collMod.put("validationLevel", comando.get("validationLevel"));
                    }
                    if (comando.containsKey("validationAction")) {
                        collMod.put("validationAction", comando.get("validationAction"));
                    }
                    db.runCommand(collMod);
                } else {
                    throw error;
                }
            }
        }
    }

    private static void esperar(Duration pausa, RuntimeException errorOriginal) {
        long ms = pausa.toMillis();
        if (ms <= 0) {
            return;
        }
        try {
            Thread.sleep(ms);
        } catch (InterruptedException interrumpido) {
            Thread.currentThread().interrupt();
            throw errorOriginal;
        }
    }

    private static MongoClient crearCliente(
            String host, int puerto, String usuario, String authBase, String clave) {
        MongoCredential credencial = MongoCredential.createCredential(
                usuario, authBase, clave.toCharArray());
        MongoClientSettings configuracion = MongoClientSettings.builder()
                .applyToClusterSettings(cluster -> cluster
                        .hosts(List.of(new ServerAddress(host, puerto)))
                        .serverSelectionTimeout(ESPERA_PETICION_MS, TimeUnit.MILLISECONDS))
                .applyToSocketSettings(socket -> socket
                        .connectTimeout(ESPERA_PETICION_MS, TimeUnit.MILLISECONDS)
                        .readTimeout(ESPERA_PETICION_MS, TimeUnit.MILLISECONDS))
                .credential(credencial)
                .build();
        return MongoClients.create(configuracion);
    }
}
