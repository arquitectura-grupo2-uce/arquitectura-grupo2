package ec.edu.uce.camello.cuentas;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;

import ec.edu.uce.camello.dominio.cuentas.DatosDelPostulante;
import ec.edu.uce.camello.dominio.cuentas.PerfilDelEstudiante;
import ec.edu.uce.camello.dominio.cuentas.Rol;
import ec.edu.uce.camello.dominio.errores.CodigoDeError;
import ec.edu.uce.camello.dominio.errores.ErrorDeNegocio;

/** Lo que Cuentas le presta a las otras partes, para que ninguna lea sus tablas. */
@Service
public class ConsultaDeCuentasServicio {

    private final ConsultaDeCuentasRepositorio repositorio;

    public ConsultaDeCuentasServicio(ConsultaDeCuentasRepositorio repositorio) {
        this.repositorio = repositorio;
    }

    /** Está vacío si el estudiante todavía no completa su perfil. */
    public Optional<PerfilDelEstudiante> buscarPerfil(long estudianteId) {
        return repositorio.buscarPerfil(estudianteId);
    }

    public DatosDelPostulante buscarPostulante(long estudianteId) {
        return repositorio.buscarPostulante(estudianteId).orElseThrow(ConsultaDeCuentasServicio::noExiste);
    }

    /** Solo se muestra a quien ya aceptaron, así que se pide aparte de los datos del local. */
    public String buscarDireccion(long negocioId) {
        return repositorio.buscarDireccion(negocioId).orElseThrow(ConsultaDeCuentasServicio::noExiste);
    }

    public Rol buscarRol(long cuentaId) {
        return repositorio.buscarRol(cuentaId).orElseThrow(ConsultaDeCuentasServicio::noExiste);
    }

    /** Vacío si la cuenta no es un negocio con el perfil completo. */
    public Optional<DatosDelLocal> buscarLocal(long negocioId) {
        return repositorio.buscarLocal(negocioId);
    }

    public Map<Long, DatosDelLocal> buscarLocales(Collection<Long> negocioIds) {
        return repositorio.buscarLocales(negocioIds);
    }

    private static ErrorDeNegocio noExiste() {
        return new ErrorDeNegocio(CodigoDeError.NO_EXISTE, "No encontramos lo que buscas.");
    }
}
