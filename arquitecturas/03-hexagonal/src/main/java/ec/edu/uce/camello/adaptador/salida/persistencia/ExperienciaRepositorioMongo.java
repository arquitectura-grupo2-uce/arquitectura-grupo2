package ec.edu.uce.camello.adaptador.salida.persistencia;

import java.util.HashMap;
import java.util.Map;

import org.bson.Document;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Repository;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Projections;
import com.mongodb.client.model.Updates;

import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.ExperienciaRepositorio;

@Repository
public class ExperienciaRepositorioMongo implements ExperienciaRepositorio {

    private final MongoCollection<Document> estudiantes;

    public ExperienciaRepositorioMongo(@Qualifier("mongoEmparejamiento") MongoDatabase base) {
        this.estudiantes = base.getCollection("estudiante");
    }

    @Override
    public Map<String, Integer> terminadosPorCategoria(long estudianteId) {
        Document estudiante = estudiantes.find(Filters.eq("_id", estudianteId))
                .projection(Projections.include("experiencia"))
                .first();
        if (estudiante == null) {
            return Map.of();
        }
        Document experiencia = estudiante.get("experiencia", Document.class);
        if (experiencia == null || experiencia.isEmpty()) {
            return Map.of();
        }
        Map<String, Integer> terminados = new HashMap<>();
        for (Map.Entry<String, Object> entrada : experiencia.entrySet()) {
            if (entrada.getValue() instanceof Number numero) {
                terminados.put(entrada.getKey(), numero.intValue());
            }
        }
        return terminados;
    }

    @Override
    public void sumarTerminado(long estudianteId, long trabajoId, String categoria) {
        DocumentosDeEstudianteMongo.asegurarExistencia(estudiantes, estudianteId);
        estudiantes.updateOne(
                Filters.and(
                        Filters.eq("_id", estudianteId),
                        Filters.ne("trabajosContados", trabajoId)),
                Updates.combine(
                        Updates.inc("experiencia." + categoria, 1),
                        Updates.push("trabajosContados", trabajoId)));
    }
}
