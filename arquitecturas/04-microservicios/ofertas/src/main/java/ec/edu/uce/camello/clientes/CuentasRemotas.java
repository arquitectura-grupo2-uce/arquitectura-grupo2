package ec.edu.uce.camello.clientes;

import java.util.Map;
import java.util.Optional;

import ec.edu.uce.camello.cuentas.DatosDelLocal;
import ec.edu.uce.camello.cuentas.dominio.Rol;

/** Lo que Ofertas pide a Cuentas por HTTP. Nunca lee la base de Cuentas. */
public interface CuentasRemotas {

    Optional<DatosDelLocal> buscarLocal(long negocioId);

    Map<Long, DatosDelLocal> consultarLocales();

    Rol buscarRol(long cuentaId);
}
