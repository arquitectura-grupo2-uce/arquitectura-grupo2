package ec.edu.uce.camello.adaptador.salida.persistencia;

import java.time.Instant;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.bson.Document;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Repository;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Projections;
import com.mongodb.client.model.Updates;

import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.GuardadosRepositorio;

@Repository
public class GuardadosRepositorioMongo implements GuardadosRepositorio {

    private final MongoCollection<Document> estudiantes;

    public GuardadosRepositorioMongo(@Qualifier("mongoEmparejamiento") MongoDatabase base) {
        this.estudiantes = base.getCollection("estudiante");
    }

    @Override
    public void guardar(long estudianteId, long ofertaId) {
        DocumentosDeEstudianteMongo.asegurarExistencia(estudiantes, estudianteId);
        Document entrada = new Document("ofertaId", ofertaId)
                .append("guardadaEn", Date.from(Instant.now()));
        estudiantes.updateOne(
                Filters.and(
                        Filters.eq("_id", estudianteId),
                        Filters.ne("guardadas.ofertaId", ofertaId)),
                Updates.push("guardadas", entrada));
    }

    @Override
    public void quitar(long estudianteId, long ofertaId) {
        estudiantes.updateOne(
                Filters.eq("_id", estudianteId),
                Updates.pull("guardadas", new Document("ofertaId", ofertaId)));
    }

    @Override
    public Set<Long> guardadasPor(long estudianteId) {
        Document estudiante = estudiantes.find(Filters.eq("_id", estudianteId))
                .projection(Projections.include("guardadas"))
                .first();
        if (estudiante == null) {
            return Set.of();
        }
        List<Document> guardadas = estudiante.getList("guardadas", Document.class, List.of());
        Set<Long> ids = new HashSet<>();
        for (Document doc : guardadas) {
            ids.add(doc.getLong("ofertaId"));
        }
        return ids;
    }
}
