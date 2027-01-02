package ec.edu.uce.camello.cuentas;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;

import ec.edu.uce.camello.dominio.cuentas.DatosDelPostulante;
import ec.edu.uce.camello.dominio.cuentas.PerfilDelEstudiante;
import ec.edu.uce.camello.dominio.cuentas.Rol;

public interface ConsultaDeCuentasRepositorio {

    Optional<PerfilDelEstudiante> buscarPerfil(long estudianteId);

    Optional<DatosDelPostulante> buscarPostulante(long estudianteId);

    Optional<DatosDelLocal> buscarLocal(long negocioId);

    Map<Long, DatosDelLocal> buscarLocales(Collection<Long> negocioIds);

    Optional<String> buscarDireccion(long negocioId);

    Optional<Rol> buscarRol(long cuentaId);
}
