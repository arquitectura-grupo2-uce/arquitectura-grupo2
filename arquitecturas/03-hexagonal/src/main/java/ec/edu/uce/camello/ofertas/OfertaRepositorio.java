package ec.edu.uce.camello.ofertas;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Optional;

import org.bson.Document;
import org.bson.types.Decimal128;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Repository;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.FindOneAndUpdateOptions;
import com.mongodb.client.model.Projections;
import com.mongodb.client.model.ReturnDocument;
import com.mongodb.client.model.Sorts;
import com.mongodb.client.model.Updates;

import ec.edu.uce.camello.adaptador.salida.persistencia.DocumentosDeTurno;
import ec.edu.uce.camello.dominio.ofertas.Oferta;
import ec.edu.uce.camello.dominio.ofertas.Turno;

@Repository
public class OfertaRepositorio {

    private static final BigDecimal SEMANAS_DEL_MES = BigDecimal.valueOf(4);
    private static final String CONTADOR_OFERTA = "oferta";

    private final MongoCollection<Document> ofertas;
    private final MongoCollection<Document> contadores;

    public OfertaRepositorio(@Qualifier("mongoOfertas") MongoDatabase base) {
        this.ofertas = base.getCollection("oferta");
        this.contadores = base.getCollection("contador");
    }

    public List<Oferta> consultarPublicadas() {
        List<Oferta> resultado = new ArrayList<>();
        ofertas.find(Filters.eq("estado", Oferta.PUBLICADA))
                .sort(Sorts.orderBy(Sorts.descending("publicadaEn"), Sorts.descending("_id")))
                .forEach(doc -> resultado.add(leerOferta(doc)));
        return resultado;
    }

    public Optional<Oferta> buscarPorId(long ofertaId) {
        Document doc = ofertas.find(Filters.eq("_id", ofertaId)).first();
        return Optional.ofNullable(doc).map(this::leerOferta);
    }

    public List<Oferta> buscarPorIds(Collection<Long> ofertaIds) {
        if (ofertaIds == null || ofertaIds.isEmpty()) {
            return List.of();
        }
        List<Oferta> resultado = new ArrayList<>();
        ofertas.find(Filters.in("_id", ofertaIds))
                .forEach(doc -> resultado.add(leerOferta(doc)));
        return resultado;
    }

    public List<Long> idsDelNegocio(long negocioId) {
        List<Long> ids = new ArrayList<>();
        ofertas.find(Filters.eq("negocioId", negocioId))
                .projection(Projections.include("_id"))
                .forEach(doc -> ids.add(doc.getLong("_id")));
        return ids;
    }

    public long crear(long negocioId, ReglasDeOferta.OfertaValidada datos) {
        long ofertaId = siguienteId();
        Document doc = new Document()
                .append("_id", ofertaId)
                .append("negocioId", negocioId)
                .append("titulo", datos.titulo())
                .append("descripcion", datos.descripcion())
                .append("categoria", datos.categoria())
                .append("turno", DocumentosDeTurno.aDocumento(datos.turno()))
                .append("pagoPorDia", new Decimal128(datos.pagoPorDia()))
                .append("formaDePago", datos.formaDePago())
                .append("estado", Oferta.PUBLICADA)
                .append("publicadaEn", Date.from(Instant.now()))
                .append("habilidades", datos.habilidades())
                .append("tareas", datos.tareas());
        ofertas.insertOne(doc);
        return ofertaId;
    }

    public List<Oferta> listarDelNegocio(long negocioId, int pagina, int tamano) {
        List<Oferta> resultado = new ArrayList<>();
        ofertas.find(Filters.eq("negocioId", negocioId))
                .sort(Sorts.orderBy(Sorts.descending("publicadaEn"), Sorts.descending("_id")))
                .skip(pagina * tamano)
                .limit(tamano)
                .forEach(doc -> resultado.add(leerOferta(doc)));
        return resultado;
    }

    public int contarDelNegocio(long negocioId) {
        return Math.toIntExact(ofertas.countDocuments(Filters.eq("negocioId", negocioId)));
    }

    public void actualizarFoto(long ofertaId, String fotoUrl) {
        if (fotoUrl == null) {
            ofertas.updateOne(Filters.eq("_id", ofertaId), Updates.unset("fotoUrl"));
        } else {
            ofertas.updateOne(Filters.eq("_id", ofertaId), Updates.set("fotoUrl", fotoUrl));
        }
    }

    public void cambiarEstado(long ofertaId, String estado) {
        String esperado = Oferta.CERRADA.equals(estado) ? Oferta.PUBLICADA : Oferta.CERRADA;
        ofertas.updateOne(
                Filters.and(Filters.eq("_id", ofertaId), Filters.eq("estado", esperado)),
                Updates.set("estado", estado));
    }

    private long siguienteId() {
        Document contador = contadores.findOneAndUpdate(
                Filters.eq("_id", CONTADOR_OFERTA),
                Updates.inc("valor", 1L),
                new FindOneAndUpdateOptions()
                        .upsert(true)
                        .returnDocument(ReturnDocument.AFTER));
        if (contador == null || contador.getLong("valor") == null) {
            throw new IllegalStateException("No se pudo generar el id de la oferta.");
        }
        return contador.getLong("valor");
    }

    private Oferta leerOferta(Document doc) {
        Turno turno = DocumentosDeTurno.desdeDocumento(doc.get("turno", Document.class));
        BigDecimal pagoPorDia = doc.get("pagoPorDia", Decimal128.class).bigDecimalValue();
        return new Oferta(
                doc.getLong("_id"),
                doc.getString("estado"),
                doc.getLong("negocioId"),
                null,
                null,
                doc.getString("titulo"),
                doc.getString("descripcion"),
                doc.getList("tareas", String.class, List.of()),
                doc.getString("categoria"),
                doc.getList("habilidades", String.class, List.of()),
                turno,
                pagoPorDia,
                turno.esDeUnSoloDia() ? null : pagoPorDia.multiply(SEMANAS_DEL_MES),
                doc.getString("formaDePago"),
                doc.getString("fotoUrl"),
                doc.getDate("publicadaEn").toInstant());
    }
}
