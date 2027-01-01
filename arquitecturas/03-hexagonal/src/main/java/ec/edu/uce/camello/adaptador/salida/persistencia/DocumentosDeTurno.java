package ec.edu.uce.camello.adaptador.salida.persistencia;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

import org.bson.Document;

import ec.edu.uce.camello.dominio.ofertas.Turno;

/** Convierte turnos entre el dominio y el formato sin zona horaria acordado en MongoDB. */
public final class DocumentosDeTurno {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private DocumentosDeTurno() {
    }

    public static Document aDocumento(Turno turno) {
        Document doc = new Document()
                .append("tipo", turno.tipo())
                .append("desde", turno.desde().format(HORA))
                .append("hasta", turno.hasta().format(HORA));
        if (turno.dia() != null) {
            doc.append("dia", turno.dia());
        }
        if (turno.fecha() != null) {
            doc.append("fecha", turno.fecha().toString());
        }
        return doc;
    }

    public static Turno desdeDocumento(Document doc) {
        String fecha = doc.getString("fecha");
        return new Turno(
                doc.getString("tipo"),
                doc.getString("dia"),
                fecha == null ? null : LocalDate.parse(fecha),
                LocalTime.parse(doc.getString("desde")),
                LocalTime.parse(doc.getString("hasta")));
    }
}
