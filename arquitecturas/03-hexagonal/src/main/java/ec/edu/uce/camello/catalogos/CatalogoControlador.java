package ec.edu.uce.camello.catalogos;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import ec.edu.uce.camello.cuentas.seguridad.Publico;
import ec.edu.uce.camello.dominio.catalogos.Catalogos;

@RestController
@Publico
public class CatalogoControlador {

    private final CatalogoServicio servicio;

    public CatalogoControlador(CatalogoServicio servicio) {
        this.servicio = servicio;
    }

    @GetMapping("/catalogos")
    public Catalogos consultarCatalogos() {
        return servicio.consultarCatalogos();
    }
}
