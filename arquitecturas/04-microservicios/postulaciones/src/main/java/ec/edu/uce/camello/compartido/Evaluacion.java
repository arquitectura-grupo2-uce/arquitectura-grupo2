package ec.edu.uce.camello.compartido;

/** Respuesta de Emparejamiento al evaluar una oferta para un estudiante. */
public record Evaluacion(
        long estudianteId,
        long ofertaId,
        boolean choca,
        Choque choque,
        Afinidad afinidad) {
}
