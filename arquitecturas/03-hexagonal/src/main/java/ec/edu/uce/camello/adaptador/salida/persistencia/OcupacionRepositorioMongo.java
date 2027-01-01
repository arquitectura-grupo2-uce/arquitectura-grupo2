package ec.edu.uce.camello.adaptador.salida.persistencia;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import org.bson.Document;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Repository;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Projections;
import com.mongodb.client.model.Updates;

import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.OcupacionRepositorio;
import ec.edu.uce.camello.dominio.emparejamiento.Bloque;
import ec.edu.uce.camello.dominio.emparejamiento.Dia;
import ec.edu.uce.camello.dominio.emparejamiento.Ocupacion;
import ec.edu.uce.camello.dominio.emparejamiento.TipoDeOcupacion;
import ec.edu.uce.camello.dominio.ofertas.Turno;

@Repository
public class OcupacionRepositorioMongo implements OcupacionRepositorio {

    private final MongoCollection<Document> estudiantes;

    public OcupacionRepositorioMongo(@Qualifier("mongoEmparejamiento") MongoDatabase base) {
        this.estudiantes = base.getCollection("estudiante");
    }

    @Override
    public List<Ocupacion> trabajosDe(long estudianteId) {
        Document estudiante = estudiantes.find(Filters.eq("_id", estudianteId))
                .projection(Projections.include("bloques"))
                .first();
        if (estudiante == null) {
            return List.of();
        }
        List<Document> bloques = estudiante.getList("bloques", Document.class, List.of());
        List<Ocupacion> resultado = new ArrayList<>(bloques.size());
        for (Document doc : bloques) {
            Document turnoDoc = doc.get("turno", Document.class);
            String fecha = turnoDoc.getString("fecha");
            LocalTime desde = LocalTime.parse(turnoDoc.getString("desde"));
            LocalTime hasta = LocalTime.parse(turnoDoc.getString("hasta"));
            Bloque bloque = fecha != null
                    ? new Bloque(LocalDate.parse(fecha), desde, hasta)
                    : new Bloque(Dia.valueOf(turnoDoc.getString("dia")).deLaSemana(), desde, hasta);
            resultado.add(new Ocupacion(TipoDeOcupacion.TRABAJO, doc.getString("titulo"), bloque));
        }
        return resultado;
    }

    @Override
    public void ocupar(long estudianteId, long trabajoId, String titulo, Turno turno) {
        DocumentosDeEstudianteMongo.asegurarExistencia(estudiantes, estudianteId);
        Document bloque = new Document()
                .append("trabajoId", trabajoId)
                .append("titulo", titulo)
                .append("turno", DocumentosDeTurno.aDocumento(turno));
        estudiantes.updateOne(
                Filters.and(
                        Filters.eq("_id", estudianteId),
                        Filters.ne("bloques.trabajoId", trabajoId)),
                Updates.push("bloques", bloque));
    }

    @Override
    public void liberar(long trabajoId) {
        estudiantes.updateMany(
                Filters.eq("bloques.trabajoId", trabajoId),
                Updates.pull("bloques", new Document("trabajoId", trabajoId)));
    }
}
