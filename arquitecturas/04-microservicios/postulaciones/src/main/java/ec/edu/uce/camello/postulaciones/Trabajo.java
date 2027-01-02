package ec.edu.uce.camello.postulaciones;

import ec.edu.uce.camello.ofertas.Oferta;

/** Aquí sí va la dirección exacta: un trabajo existe solo desde que aceptan al estudiante. */
public record Trabajo(
        long id,
        EstadoDeTrabajo estado,
        Oferta oferta,
        EstudianteDelTrabajo estudiante,
        String direccion,
        boolean puedoCalificar) {

    public record EstudianteDelTrabajo(long id, String nombre, String fotoUrl) {
    }
}
