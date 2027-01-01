package ec.edu.uce.camello.cuentas;

import java.time.Clock;
import java.time.Instant;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ec.edu.uce.camello.cuentas.dominio.ReglasDeCodigo;
import ec.edu.uce.camello.cuentas.dominio.ReglasDeCuenta;
import ec.edu.uce.camello.cuentas.dominio.ReglasDeSesion;
import ec.edu.uce.camello.cuentas.seguridad.SesionAutenticada;
import ec.edu.uce.camello.cuentas.seguridad.TokensDeSesion;
import ec.edu.uce.camello.errores.CodigoDeError;
import ec.edu.uce.camello.errores.ErrorDeNegocio;

/** Pide códigos, inicia sesión con código, renueva tokens de uso único y cierra sesión. */
@Service
public class SesionServicio {

    private final CuentaRepositorio cuentas;
    private final CodigoRepositorio codigos;
    private final SesionRepositorio sesiones;
    private final EmisorDeCodigos emisor;
    private final TokensDeSesion tokens;
    private final Clock reloj;

    public SesionServicio(
            CuentaRepositorio cuentas,
            CodigoRepositorio codigos,
            SesionRepositorio sesiones,
            EmisorDeCodigos emisor,
            TokensDeSesion tokens,
            Clock reloj) {
        this.cuentas = cuentas;
        this.codigos = codigos;
        this.sesiones = sesiones;
        this.emisor = emisor;
        this.tokens = tokens;
        this.reloj = reloj;
    }

    /** Responde igual exista o no la cuenta, para no revelar quién está registrado. */
    @Transactional
    public void solicitarCodigo(PedidoDeCodigo pedido) {
        String correo = ReglasDeCuenta.validarCorreo(pedido == null ? null : pedido.correo());
        Instant ahora = reloj.instant();
        cuentas.buscarPorCorreo(correo)
                .ifPresent(cuenta -> emisor.emitirYEnviar(cuenta.id(), cuenta.correo(), ahora));
    }

    @Transactional(noRollbackFor = ErrorDeNegocio.class)
    public Sesion iniciarSesion(Ingreso ingreso) {
        ReglasDeCuenta.IngresoValidado datos = ReglasDeCuenta.validarIngreso(
                ingreso == null ? null : ingreso.correo(),
                ingreso == null ? null : ingreso.codigo());
        Instant ahora = reloj.instant();

        Cuenta cuenta = cuentas.buscarPorCorreo(datos.correo())
                .orElseThrow(SesionServicio::codigoInvalido);
        ReglasDeCodigo.CodigoGuardado codigo = codigos.buscarUltimoParaActualizar(cuenta.id())
                .orElseThrow(SesionServicio::codigoInvalido);

        String huella = tokens.huellaDeCodigo(datos.codigo());
        ReglasDeCodigo.EstadoDeCodigo estado = ReglasDeCodigo.evaluar(codigo, huella, ahora);
        if (estado == ReglasDeCodigo.EstadoDeCodigo.INCORRECTO) {
            // El contador debe persistirse aunque el intento responda 401.
            codigos.registrarIntentoFallido(codigo.id());
            throw codigoInvalido();
        }
        if (estado != ReglasDeCodigo.EstadoDeCodigo.SIRVE) {
            throw codigoInvalido();
        }

        codigos.marcarUsado(codigo.id(), ahora);
        if (!cuenta.correoVerificado()) {
            cuentas.marcarCorreoVerificado(cuenta.id());
        }
        Cuenta cuentaVerificada = new Cuenta(
                cuenta.id(), cuenta.rol(), cuenta.nombre(), cuenta.correo(), true);
        return abrirSesion(cuentaVerificada, ahora);
    }

    @Transactional(noRollbackFor = ErrorDeNegocio.class)
    public Sesion renovar(Renovacion renovacion) {
        String tokenPresentado = ReglasDeCuenta.validarRenovacion(
                renovacion == null ? null : renovacion.tokenDeRenovacion());
        Instant ahora = reloj.instant();
        TokensDeSesion.TokenDeRenovacion token = tokens.verificarRenovacion(tokenPresentado, ahora);

        ReglasDeSesion.SesionGuardada sesion = sesiones.buscarParaActualizar(token.sesionId())
                .filter(encontrada -> encontrada.cuentaId() == token.cuentaId())
                .orElseThrow(SesionServicio::sinSesion);

        ReglasDeSesion.ResultadoDeRenovacion resultado = ReglasDeSesion.evaluarRenovacion(
                sesion, tokens.huellaDeRenovacion(tokenPresentado), ahora);
        if (resultado == ReglasDeSesion.ResultadoDeRenovacion.REUTILIZADA) {
            // Un token ya gastado cierra la sesión; el cierre debe persistir aunque responda 401.
            sesiones.cerrar(sesion.id(), ahora);
            throw sinSesion();
        }
        if (resultado != ReglasDeSesion.ResultadoDeRenovacion.RENOVAR) {
            throw sinSesion();
        }

        Cuenta cuenta = cuentas.buscarPorId(sesion.cuentaId())
                .orElseThrow(SesionServicio::sinSesion);
        return rotarSesion(cuenta, sesion.id(), ahora);
    }

    @Transactional
    public void cerrarSesion(long sesionId) {
        sesiones.revocarRenovacion(sesionId, ReglasDeSesion.marcadorDeRevocacion());
    }

    @Transactional(readOnly = true)
    public SesionAutenticada autenticar(String token) {
        Instant ahora = reloj.instant();
        TokensDeSesion.TokenDeAcceso datos = tokens.verificarAcceso(token, ahora);
        sesiones.buscarPorId(datos.sesionId())
                .filter(encontrada -> encontrada.cuentaId() == datos.cuentaId())
                .filter(ReglasDeSesion::sigueActiva)
                .orElseThrow(SesionServicio::sinSesion);
        return new SesionAutenticada(datos.cuentaId(), datos.sesionId(), datos.rol());
    }

    private Sesion abrirSesion(Cuenta cuenta, Instant ahora) {
        Instant venceRenovacion = ReglasDeSesion.venceRenovacionDesde(ahora);
        long sesionId = sesiones.crear(cuenta.id(), ahora, venceRenovacion);
        TokensDeSesion.TokenEmitido renovacion = tokens.emitirRenovacion(cuenta.id(), sesionId, ahora);
        sesiones.registrarRenovacion(sesionId, tokens.huellaDeRenovacion(renovacion.token()), renovacion.venceEn());
        return armarSesion(cuenta, sesionId, renovacion, ahora);
    }

    private Sesion rotarSesion(Cuenta cuenta, long sesionId, Instant ahora) {
        TokensDeSesion.TokenEmitido renovacion = tokens.emitirRenovacion(cuenta.id(), sesionId, ahora);
        sesiones.registrarRenovacion(
                sesionId, tokens.huellaDeRenovacion(renovacion.token()), renovacion.venceEn());
        return armarSesion(cuenta, sesionId, renovacion, ahora);
    }

    private Sesion armarSesion(
            Cuenta cuenta, long sesionId, TokensDeSesion.TokenEmitido renovacion, Instant ahora) {
        TokensDeSesion.TokenEmitido acceso = tokens.emitirAcceso(cuenta.id(), sesionId, cuenta.rol(), ahora);
        boolean perfilCompleto = cuentas.perfilCompleto(cuenta.id(), cuenta.rol());
        return new Sesion(
                acceso.token(),
                acceso.venceEn(),
                renovacion.token(),
                cuenta,
                perfilCompleto);
    }

    private static ErrorDeNegocio codigoInvalido() {
        return new ErrorDeNegocio(
                CodigoDeError.CODIGO_INVALIDO, "Pide un código nuevo e inténtalo otra vez.");
    }

    private static ErrorDeNegocio sinSesion() {
        return new ErrorDeNegocio(CodigoDeError.SIN_SESION, "Inicia sesión para continuar.");
    }
}
