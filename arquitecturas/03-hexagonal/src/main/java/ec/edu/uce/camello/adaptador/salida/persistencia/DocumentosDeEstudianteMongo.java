package ec.edu.uce.camello.adaptador.salida.persistencia;

import com.mongodb.ErrorCategory;
import com.mongodb.MongoWriteException;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.UpdateOptions;
import com.mongodb.client.model.Updates;

import org.bson.Document;

/** Apoyo común para asegurar el documento base del estudiante en Emparejamiento sin duplicados. */
final class DocumentosDeEstudianteMongo {

    private DocumentosDeEstudianteMongo() {
    }

    static void asegurarExistencia(MongoCollection<Document> coleccion, long estudianteId) {
        try {
            coleccion.updateOne(
                    Filters.eq("_id", estudianteId),
                    Updates.setOnInsert("_id", estudianteId),
                    new UpdateOptions().upsert(true));
        } catch (MongoWriteException error) {
            if (error.getError().getCategory() != ErrorCategory.DUPLICATE_KEY) {
                throw error;
            }
        }
    }
}
