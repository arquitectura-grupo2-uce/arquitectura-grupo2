package ec.edu.uce.camello.dominio.ofertas;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record Oferta(
        long id,
        String estado,
        long negocioId,
        String nombreNegocio,
        String barrio,
        String titulo,
        String descripcion,
        List<String> tareas,
        String categoria,
        List<String> habilidades,
        Turno turno,
        BigDecimal pagoPorDia,
        BigDecimal pagoMensualEstimado,
        String formaDePago,
        String fotoUrl,
        Instant publicadaEn) {

    public static final String PUBLICADA = "PUBLICADA";
    public static final String CERRADA = "CERRADA";

    public boolean estaCerrada() {
        return CERRADA.equals(estado);
    }

    public Oferta conNegocio(String nombre, String barrioDelNegocio) {
        return new Oferta(id, estado, negocioId, nombre, barrioDelNegocio, titulo, descripcion, tareas,
                categoria, habilidades, turno, pagoPorDia, pagoMensualEstimado, formaDePago, fotoUrl,
                publicadaEn);
    }

    public Oferta conFoto(String nuevaFotoUrl) {
        return new Oferta(id, estado, negocioId, nombreNegocio, barrio, titulo, descripcion, tareas,
                categoria, habilidades, turno, pagoPorDia, pagoMensualEstimado, formaDePago, nuevaFotoUrl,
                publicadaEn);
    }
}
