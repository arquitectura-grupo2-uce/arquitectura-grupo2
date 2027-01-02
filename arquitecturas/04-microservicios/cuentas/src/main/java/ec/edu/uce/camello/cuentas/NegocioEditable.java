package ec.edu.uce.camello.cuentas;

import java.util.List;

/** Datos que el negocio puede editar de su perfil. La dirección no sale del perfil público. */
public record NegocioEditable(
        String nombreNegocio,
        String tipo,
        String barrio,
        List<String> buscaAyudaEn,
        List<String> estilos,
        List<String> promesas,
        String direccion,
        List<String> pideRevisionDe) {
}
