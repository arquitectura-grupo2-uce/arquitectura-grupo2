package ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import ec.edu.uce.camello.dominio.cuentas.Nota;
import ec.edu.uce.camello.dominio.cuentas.NotaDelNegocio;

public interface NotaRepositorio {

    Nota notaDelEstudiante(long estudianteId);

    NotaDelNegocio notaDelNegocio(List<Long> ofertaIds);

    int estudiantesQueTrabajaron(List<Long> ofertaIds);

    Map<Long, BigDecimal> notasPorOfertaTerminada(long estudianteId);
}
