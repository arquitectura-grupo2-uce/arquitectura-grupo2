package ec.edu.uce.camello.cuentas;

import java.util.List;

/** Datos públicos que el negocio muestra en su perfil. */
public record DatosDelNegocio(
        String nombreNegocio,
        String tipo,
        String barrio,
        List<String> buscaAyudaEn,
        List<String> estilos,
        List<String> promesas) {
}
