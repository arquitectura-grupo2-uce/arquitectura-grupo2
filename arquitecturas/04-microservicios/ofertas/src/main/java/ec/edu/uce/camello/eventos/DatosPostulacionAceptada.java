package ec.edu.uce.camello.eventos;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Datos mínimos que Ofertas usa de PostulacionAceptada para cerrar la oferta. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DatosPostulacionAceptada(Long ofertaId) {
}
