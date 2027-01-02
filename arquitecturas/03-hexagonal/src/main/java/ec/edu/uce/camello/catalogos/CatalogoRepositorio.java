package ec.edu.uce.camello.catalogos;

import java.util.List;

import ec.edu.uce.camello.dominio.catalogos.Catalogos;

public interface CatalogoRepositorio {

    List<Catalogos.Carrera> consultarCarreras();

    List<Catalogos.Categoria> consultarCategorias();

    List<Catalogos.Barrio> consultarBarrios();

    List<String> consultarTiposDeNegocio();

    List<Catalogos.Gusto> consultarGustos();
}
