package ec.edu.uce.camello.catalogos;

import org.springframework.stereotype.Service;

import ec.edu.uce.camello.dominio.catalogos.Catalogos;

@Service
public class CatalogoServicio {

    private final CatalogoRepositorio repositorio;

    public CatalogoServicio(CatalogoRepositorio repositorio) {
        this.repositorio = repositorio;
    }

    public Catalogos consultarCatalogos() {
        return new Catalogos(
                repositorio.consultarCarreras(),
                repositorio.consultarCategorias(),
                repositorio.consultarBarrios(),
                repositorio.consultarTiposDeNegocio(),
                repositorio.consultarGustos());
    }
}
