package ec.edu.uce.camello.cuentas;

import java.util.Optional;

import ec.edu.uce.camello.cuentas.dominio.ReglasDeCuenta;
import ec.edu.uce.camello.dominio.cuentas.Rol;

public interface CuentaRepositorio {

    boolean existeCorreo(String correo);

    Optional<Cuenta> buscarPorCorreo(String correo);

    Optional<Cuenta> buscarPorId(long cuentaId);

    Optional<String> buscarFotoUrl(long cuentaId);

    Cuenta crear(ReglasDeCuenta.CuentaValidada datos, String fotoUrl);

    void marcarCorreoVerificado(long cuentaId);

    boolean perfilCompleto(long cuentaId, Rol rol);
}
