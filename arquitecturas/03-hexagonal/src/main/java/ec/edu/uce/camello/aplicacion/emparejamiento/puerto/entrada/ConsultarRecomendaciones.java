package ec.edu.uce.camello.aplicacion.emparejamiento.puerto.entrada;

import ec.edu.uce.camello.dominio.emparejamiento.FiltroDeRecomendaciones;
import ec.edu.uce.camello.dominio.emparejamiento.PaginaDeRecomendaciones;
import ec.edu.uce.camello.dominio.emparejamiento.Recomendacion;

public interface ConsultarRecomendaciones {

    PaginaDeRecomendaciones listar(long estudianteId, FiltroDeRecomendaciones filtro, int pagina, int tamano);

    Recomendacion ver(long estudianteId, long ofertaId);
}
