package ec.edu.uce.camello.ofertas;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import ec.edu.uce.camello.cuentas.seguridad.Publico;

/** Endpoints internos para Emparejamiento y Postulaciones; no se exponen por el gateway. */
@RestController
@RequestMapping("/interno")
@Publico
public class OfertasInternoControlador {

    private final OfertaServicio ofertas;

    public OfertasInternoControlador(OfertaServicio ofertas) {
        this.ofertas = ofertas;
    }

    @GetMapping("/ofertas/publicadas")
    public List<Oferta> consultarPublicadas() {
        return ofertas.consultarPublicadas();
    }

    @GetMapping("/ofertas/{id}")
    public Oferta buscarOferta(@PathVariable long id) {
        return ofertas.buscarOferta(id);
    }

    @GetMapping("/ofertas")
    public List<Oferta> buscarOfertas(@RequestParam(required = false) List<Long> ids) {
        return ofertas.buscarOfertas(ids);
    }

    @GetMapping("/negocios/{id}/ofertas/ids")
    public List<Long> idsDelNegocio(@PathVariable long id) {
        return ofertas.idsDelNegocio(id);
    }
}
