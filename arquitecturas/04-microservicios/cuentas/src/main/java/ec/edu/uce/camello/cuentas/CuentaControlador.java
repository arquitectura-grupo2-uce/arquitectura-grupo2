package ec.edu.uce.camello.cuentas;

import java.io.IOException;
import java.io.UncheckedIOException;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import ec.edu.uce.camello.cuentas.seguridad.Publico;
import ec.edu.uce.camello.cuentas.seguridad.SesionAutenticada;

@RestController
public class CuentaControlador {

    private final CuentaServicio cuentas;
    private final SesionServicio sesiones;

    public CuentaControlador(CuentaServicio cuentas, SesionServicio sesiones) {
        this.cuentas = cuentas;
        this.sesiones = sesiones;
    }

    @PostMapping("/cuentas")
    @ResponseStatus(HttpStatus.CREATED)
    @Publico
    public Cuenta crearCuenta(
            @RequestParam(name = "rol", required = false) String rol,
            @RequestParam(name = "nombre", required = false) String nombre,
            @RequestParam(name = "correo", required = false) String correo,
            @RequestParam(name = "aceptaTerminos", required = false) String aceptaTerminos,
            @RequestPart(name = "foto", required = false) MultipartFile foto) {
        return cuentas.registrar(leerFoto(foto), rol, nombre, correo, aceptaTerminos);
    }

    @PostMapping("/codigos")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Publico
    public void pedirCodigo(@RequestBody(required = false) PedidoDeCodigo pedido) {
        sesiones.solicitarCodigo(pedido);
    }

    @PostMapping("/sesiones")
    @ResponseStatus(HttpStatus.CREATED)
    @Publico
    public Sesion iniciarSesion(@RequestBody(required = false) Ingreso ingreso) {
        return sesiones.iniciarSesion(ingreso);
    }

    @PostMapping("/sesiones/renovacion")
    @ResponseStatus(HttpStatus.CREATED)
    @Publico
    public Sesion renovarSesion(@RequestBody(required = false) Renovacion renovacion) {
        return sesiones.renovar(renovacion);
    }

    @DeleteMapping("/sesiones/actual")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cerrarSesion(SesionAutenticada sesion) {
        sesiones.cerrarSesion(sesion.sesionId());
    }

    private static ArchivoDeFoto leerFoto(MultipartFile foto) {
        if (foto == null) {
            return null;
        }
        try {
            return new ArchivoDeFoto(foto.getContentType(), foto.getSize(), foto.getBytes());
        } catch (IOException error) {
            throw new UncheckedIOException("No se pudo leer la foto de perfil.", error);
        }
    }
}
