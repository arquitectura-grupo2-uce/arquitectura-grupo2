package ec.edu.uce.camello.eventos;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Datos mínimos que Ofertas usa de EleccionDeshecha para reabrir la oferta. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DatosEleccionDeshecha(Long ofertaId) {
}
