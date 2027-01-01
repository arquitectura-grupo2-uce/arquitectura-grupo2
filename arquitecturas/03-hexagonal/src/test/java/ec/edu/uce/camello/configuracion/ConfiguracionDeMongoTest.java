package ec.edu.uce.camello.configuracion;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;

import org.bson.BsonDocument;
import org.bson.BsonInt32;
import org.bson.BsonString;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.junit.jupiter.api.Test;

import com.mongodb.MongoCommandException;
import com.mongodb.MongoSocketException;
import com.mongodb.MongoTimeoutException;
import com.mongodb.ServerAddress;
import com.mongodb.client.MongoDatabase;

class ConfiguracionDeMongoTest {

    @Test
    void reintentaCuandoFallaPorTiempoOConexionYLuegoFunciona() {
        MongoDatabase db = mock(MongoDatabase.class);
        when(db.runCommand(any(Bson.class)))
                .thenThrow(new MongoTimeoutException("Sin servidor aún"))
                .thenThrow(new MongoSocketException("Conexión rechazada", new ServerAddress("127.0.0.1", 27018)))
                .thenReturn(new Document("ok", 1));

        ConfiguracionDeMongo.aplicarEsquema(
                db, "db/mongo/emparejamiento.json", Duration.ofSeconds(1), Duration.ofMillis(5));

        verify(db, times(4)).runCommand(any(Bson.class));
    }

    @Test
    void noReintentaErroresDeCredencialesNiDeValidador() {
        MongoDatabase db = mock(MongoDatabase.class);
        BsonDocument respuesta = new BsonDocument("ok", new BsonInt32(0))
                .append("code", new BsonInt32(13))
                .append("errmsg", new BsonString("Unauthorized"));
        MongoCommandException error = new MongoCommandException(
                respuesta, new ServerAddress("127.0.0.1", 27018));
        when(db.runCommand(any(Bson.class))).thenThrow(error);

        assertThatThrownBy(() -> ConfiguracionDeMongo.aplicarEsquema(
                db, "db/mongo/emparejamiento.json", Duration.ofSeconds(1), Duration.ofMillis(5)))
                .isSameAs(error);

        verify(db, times(1)).runCommand(any(Bson.class));
    }

    @Test
    void devuelveElErrorOriginalCuandoSeAgotaElTiempoDeReintento() {
        MongoDatabase db = mock(MongoDatabase.class);
        MongoTimeoutException ultimo = new MongoTimeoutException("Mongo no respondió");
        when(db.runCommand(any(Bson.class))).thenThrow(ultimo);

        assertThatThrownBy(() -> ConfiguracionDeMongo.aplicarEsquema(
                db, "db/mongo/emparejamiento.json", Duration.ofMillis(20), Duration.ofMillis(5)))
                .isSameAs(ultimo);
    }
}
