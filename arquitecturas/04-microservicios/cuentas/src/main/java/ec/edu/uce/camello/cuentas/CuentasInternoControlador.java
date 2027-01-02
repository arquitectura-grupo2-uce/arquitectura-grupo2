package ec.edu.uce.camello.cuentas;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import ec.edu.uce.camello.cuentas.dominio.Rol;
import ec.edu.uce.camello.cuentas.seguridad.Publico;
import ec.edu.uce.camello.errores.CodigoDeError;
import ec.edu.uce.camello.errores.ErrorDeNegocio;

/**
 * Endpoints internos para los demás servicios; no se exponen por el gateway.
 * Los datos privados del sector del estudiante nunca salen por /postulante.
 */
@RestController
@RequestMapping("/interno")
@Publico
public class CuentasInternoControlador {

    private final ConsultaDeCuentasServicio consultas;

    public CuentasInternoControlador(ConsultaDeCuentasServicio consultas) {
        this.consultas = consultas;
    }

    @GetMapping("/estudiantes/{id}/perfil")
    public PerfilDelEstudiante perfilDelEstudiante(@PathVariable long id) {
        return consultas.buscarPerfil(id)
                .orElseThrow(() -> new ErrorDeNegocio(CodigoDeError.PERFIL_INCOMPLETO,
                        "El estudiante aún no completó su perfil."));
    }

    @GetMapping("/estudiantes/{id}/postulante")
    public DatosDelPostulante datosDelPostulante(@PathVariable long id) {
        return consultas.buscarPostulante(id);
    }

    @GetMapping("/negocios/{id}/direccion")
    public DireccionNegocio direccionDelNegocio(@PathVariable long id) {
        return new DireccionNegocio(consultas.buscarDireccion(id));
    }

    @GetMapping("/cuentas/{id}/rol")
    public RolDeCuenta rolDeCuenta(@PathVariable long id) {
        return new RolDeCuenta(consultas.buscarRol(id));
    }

    @GetMapping("/negocios/{id}/local")
    public DatosDelLocal localDelNegocio(@PathVariable long id) {
        return consultas.buscarLocal(id)
                .orElseThrow(() -> new ErrorDeNegocio(CodigoDeError.NO_EXISTE,
                        "El negocio aún no completó su perfil."));
    }

    @GetMapping("/negocios/locales")
    public List<NegocioConId> locales() {
        return consultas.consultarLocales().entrySet().stream()
                .map(entrada -> new NegocioConId(entrada.getKey(),
                        entrada.getValue().nombre(), entrada.getValue().barrio()))
                .collect(Collectors.toList());
    }

    record DireccionNegocio(String direccion) {
    }

    record RolDeCuenta(Rol rol) {
    }

    record NegocioConId(long negocioId, String nombre, String barrio) {
    }
}
