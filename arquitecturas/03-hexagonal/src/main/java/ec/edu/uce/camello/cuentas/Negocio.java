package ec.edu.uce.camello.cuentas;

import java.time.LocalDate;
import java.util.List;

import ec.edu.uce.camello.dominio.cuentas.NotaDelNegocio;

/** El perfil público de un negocio: nunca incluye la dirección exacta ni el correo. */
public record Negocio(
        long id,
        String nombreNegocio,
        String tipo,
        String barrio,
        List<String> buscaAyudaEn,
        List<String> estilos,
        List<String> promesas,
        String responsable,
        String fotoUrl,
        LocalDate desde,
        int estudiantesQueTrabajaron,
        Seguridad seguridad,
        NotaDelNegocio nota) {

    public DatosDelNegocio datosPublicos() {
        return new DatosDelNegocio(nombreNegocio, tipo, barrio, buscaAyudaEn, estilos, promesas);
    }
}
