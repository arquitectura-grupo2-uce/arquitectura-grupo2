package ec.edu.uce.camello.postulaciones;

import org.springframework.stereotype.Service;

import ec.edu.uce.camello.cuentas.HistorialDelNegocio;
import ec.edu.uce.camello.cuentas.NotaDelNegocio;
import ec.edu.uce.camello.ofertas.OfertasApi;

/**
 * Implementa el puerto que Cuentas usa para la nota visible y los estudiantes que trabajaron
 * en un negocio, con las tablas de Postulaciones y los ids de oferta que presta Ofertas.
 */
@Service
class HistorialDelNegocioServicio implements HistorialDelNegocio {

    private final NotaRepositorio notas;
    private final OfertasApi ofertas;

    public HistorialDelNegocioServicio(NotaRepositorio notas, OfertasApi ofertas) {
        this.notas = notas;
        this.ofertas = ofertas;
    }

    @Override
    public NotaDelNegocio notaDelNegocio(long negocioId) {
        return notas.notaDelNegocio(ofertas.idsDelNegocio(negocioId));
    }

    @Override
    public int estudiantesQueTrabajaron(long negocioId) {
        return notas.estudiantesQueTrabajaron(ofertas.idsDelNegocio(negocioId));
    }
}
