package ec.edu.uce.camello.cuentas;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import ec.edu.uce.camello.cuentas.dominio.Rol;
import ec.edu.uce.camello.cuentas.seguridad.RequiereRol;
import ec.edu.uce.camello.cuentas.seguridad.SesionAutenticada;

@RestController
public class NegocioControlador {

    private final NegocioServicio negocios;

    public NegocioControlador(NegocioServicio negocios) {
        this.negocios = negocios;
    }

    @GetMapping("/negocios/yo")
    @RequiereRol(Rol.EMPLEADOR)
    public MiNegocio verMiNegocio(SesionAutenticada sesion) {
        return negocios.verMiNegocio(sesion.cuentaId());
    }

    @PutMapping("/negocios/yo")
    @RequiereRol(Rol.EMPLEADOR)
    public MiNegocio guardarMiNegocio(
            SesionAutenticada sesion,
            @RequestBody NegocioEditable datos) {
        return negocios.guardarMiNegocio(sesion.cuentaId(), datos);
    }

    @GetMapping("/negocios/{negocioId}")
    public Negocio verNegocio(@PathVariable long negocioId) {
        return negocios.verNegocio(negocioId);
    }
}
