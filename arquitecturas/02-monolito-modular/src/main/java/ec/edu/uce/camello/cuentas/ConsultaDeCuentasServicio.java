package ec.edu.uce.camello.cuentas;

import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;

import ec.edu.uce.camello.cuentas.dominio.Rol;
import ec.edu.uce.camello.errores.CodigoDeError;
import ec.edu.uce.camello.errores.ErrorDeNegocio;

@Service
class ConsultaDeCuentasServicio implements CuentasApi {

    private final ConsultaDeCuentasRepositorio repositorio;
    private final AlmacenDeFotos fotos;

    ConsultaDeCuentasServicio(ConsultaDeCuentasRepositorio repositorio, AlmacenDeFotos fotos) {
        this.repositorio = repositorio;
        this.fotos = fotos;
    }

    @Override
    public Optional<PerfilDelEstudiante> buscarPerfil(long estudianteId) {
        return repositorio.buscarPerfil(estudianteId);
    }

    @Override
    public DatosDelPostulante buscarPostulante(long estudianteId) {
        return repositorio.buscarPostulante(estudianteId).orElseThrow(ConsultaDeCuentasServicio::noExiste);
    }

    @Override
    public String buscarDireccion(long negocioId) {
        return repositorio.buscarDireccion(negocioId).orElseThrow(ConsultaDeCuentasServicio::noExiste);
    }

    @Override
    public Rol buscarRol(long cuentaId) {
        return repositorio.buscarRol(cuentaId).orElseThrow(ConsultaDeCuentasServicio::noExiste);
    }

    @Override
    public Optional<DatosDelLocal> buscarLocal(long negocioId) {
        return repositorio.buscarLocal(negocioId);
    }

    @Override
    public Map<Long, DatosDelLocal> consultarLocales() {
        return repositorio.consultarLocales();
    }

    @Override
    public String guardarFoto(byte[] contenido, String extension) {
        return fotos.guardar(contenido, extension);
    }

    @Override
    public void eliminarFoto(String fotoUrl) {
        fotos.eliminar(fotoUrl);
    }

    private static ErrorDeNegocio noExiste() {
        return new ErrorDeNegocio(CodigoDeError.NO_EXISTE, "No encontramos lo que buscas.");
    }
}
