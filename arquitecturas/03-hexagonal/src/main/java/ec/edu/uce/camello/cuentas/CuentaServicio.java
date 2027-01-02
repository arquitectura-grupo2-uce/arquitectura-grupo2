package ec.edu.uce.camello.cuentas;

import java.time.Clock;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import ec.edu.uce.camello.aplicacion.comun.puerto.salida.Transaccion;
import ec.edu.uce.camello.cuentas.dominio.ReglasDeCuenta;
import ec.edu.uce.camello.dominio.errores.CodigoDeError;
import ec.edu.uce.camello.dominio.errores.ErrorDeNegocio;

/** Registra la cuenta, guarda su foto y envía el primer código al correo. */
@Service
public class CuentaServicio {

    private final CuentaRepositorio cuentas;
    private final AlmacenDeFotos fotos;
    private final EmisorDeCodigos emisor;
    private final Transaccion transacciones;
    private final Clock reloj;

    public CuentaServicio(
            CuentaRepositorio cuentas,
            AlmacenDeFotos fotos,
            EmisorDeCodigos emisor,
            @Qualifier("transaccionDeCuentas") Transaccion transacciones,
            Clock reloj) {
        this.cuentas = cuentas;
        this.fotos = fotos;
        this.emisor = emisor;
        this.transacciones = transacciones;
        this.reloj = reloj;
    }

    public Cuenta registrar(
            ArchivoDeFoto foto, String rol, String nombre, String correo, String aceptaTerminos) {
        boolean llegaFoto = foto != null;
        ReglasDeCuenta.CuentaValidada validada = ReglasDeCuenta.validarRegistro(
                rol,
                nombre,
                correo,
                aceptaTerminos,
                llegaFoto,
                llegaFoto ? foto.tipoContenido() : null,
                llegaFoto ? foto.pesoEnBytes() : 0,
                llegaFoto ? foto.contenido() : null);

        if (cuentas.existeCorreo(validada.correo())) {
            throw new ErrorDeNegocio(CodigoDeError.CUENTA_EXISTENTE, "Ese correo ya está registrado.");
        }

        String fotoUrl = fotos.guardar(foto.contenido(), validada.extensionDeFoto());
        try {
            return transacciones.ejecutar(() -> {
                Cuenta cuenta = cuentas.crear(validada, fotoUrl);
                emisor.emitirYEnviar(cuenta.id(), cuenta.correo(), reloj.instant());
                return cuenta;
            });
        } catch (RuntimeException error) {
            fotos.eliminar(fotoUrl);
            throw error;
        }
    }
}
