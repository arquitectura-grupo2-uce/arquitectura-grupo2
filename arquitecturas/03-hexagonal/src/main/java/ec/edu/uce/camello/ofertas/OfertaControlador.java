package ec.edu.uce.camello.ofertas;

import java.io.IOException;
import java.io.UncheckedIOException;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import ec.edu.uce.camello.cuentas.ArchivoDeFoto;
import ec.edu.uce.camello.dominio.cuentas.Rol;
import ec.edu.uce.camello.cuentas.seguridad.RequiereRol;
import ec.edu.uce.camello.cuentas.seguridad.SesionAutenticada;
import ec.edu.uce.camello.dominio.ofertas.Oferta;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@RestController
public class OfertaControlador {

    private final OfertaServicio ofertas;

    public OfertaControlador(OfertaServicio ofertas) {
        this.ofertas = ofertas;
    }

    @PostMapping("/ofertas")
    @ResponseStatus(HttpStatus.CREATED)
    @RequiereRol(Rol.EMPLEADOR)
    public Oferta publicarOferta(
            SesionAutenticada sesion,
            @RequestBody(required = false) OfertaNueva datos) {
        return ofertas.publicar(sesion.cuentaId(), datos);
    }

    @GetMapping("/ofertas/mias")
    @RequiereRol(Rol.EMPLEADOR)
    public PaginaDeOfertas listarMisOfertas(
            SesionAutenticada sesion,
            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "Empieza en 0") int pagina,
            @RequestParam(defaultValue = "20")
            @Min(value = 1, message = "Debe estar entre 1 y 50")
            @Max(value = 50, message = "Debe estar entre 1 y 50") int tamano) {
        return ofertas.listarMisOfertas(sesion.cuentaId(), pagina, tamano);
    }

    @GetMapping("/ofertas/{ofertaId}")
    public Oferta verOferta(@PathVariable long ofertaId) {
        return ofertas.buscarOferta(ofertaId);
    }

    @PutMapping("/ofertas/{ofertaId}/foto")
    @RequiereRol(Rol.EMPLEADOR)
    public Oferta guardarFotoDeOferta(
            SesionAutenticada sesion,
            @PathVariable long ofertaId,
            @RequestPart(name = "foto", required = false) MultipartFile foto) {
        return ofertas.guardarFoto(sesion.cuentaId(), ofertaId, leerFoto(foto));
    }

    private static ArchivoDeFoto leerFoto(MultipartFile foto) {
        if (foto == null) {
            return null;
        }
        try {
            return new ArchivoDeFoto(foto.getContentType(), foto.getSize(), foto.getBytes());
        } catch (IOException error) {
            throw new UncheckedIOException("No se pudo leer la foto de la oferta.", error);
        }
    }
}
