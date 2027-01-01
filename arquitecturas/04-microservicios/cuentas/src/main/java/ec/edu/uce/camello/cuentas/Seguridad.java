package ec.edu.uce.camello.cuentas;

import ec.edu.uce.camello.cuentas.dominio.EstadoDeRevision;

/** Señales públicas de confianza del negocio. */
public record Seguridad(
        boolean correoVerificado,
        EstadoDeRevision identidad,
        EstadoDeRevision direccion) {
}
