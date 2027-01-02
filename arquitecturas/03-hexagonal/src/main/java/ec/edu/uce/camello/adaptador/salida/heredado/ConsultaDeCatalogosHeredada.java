package ec.edu.uce.camello.adaptador.salida.heredado;

import org.springframework.stereotype.Component;

import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.ConsultaDeCatalogos;
import ec.edu.uce.camello.catalogos.CatalogoServicio;
import ec.edu.uce.camello.dominio.catalogos.Catalogos;

/** Adaptador temporal hasta CAM-51 para consultar catálogos desde el paquete heredado. */
@Component
public class ConsultaDeCatalogosHeredada implements ConsultaDeCatalogos {

    private final CatalogoServicio catalogos;

    public ConsultaDeCatalogosHeredada(CatalogoServicio catalogos) {
        this.catalogos = catalogos;
    }

    @Override
    public Catalogos consultarCatalogos() {
        return catalogos.consultarCatalogos();
    }
}
