package ec.edu.uce.camello.cuentas;

import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ec.edu.uce.camello.catalogos.CatalogoServicio;
import ec.edu.uce.camello.catalogos.Catalogos;
import ec.edu.uce.camello.cuentas.dominio.EstadoDeRevision;
import ec.edu.uce.camello.cuentas.dominio.ReglasDePerfilNegocio;
import ec.edu.uce.camello.cuentas.dominio.Rol;
import ec.edu.uce.camello.errores.CodigoDeError;
import ec.edu.uce.camello.errores.ErrorDeNegocio;
import ec.edu.uce.camello.eventos.EventosDeCuentas;

/** Lee y guarda el perfil del negocio; la dirección y el correo solo salen en /negocios/yo. */
@Service
public class NegocioServicio {

    private final CuentaRepositorio cuentas;
    private final NegocioRepositorio negocios;
    private final CatalogoServicio catalogos;
    private final HistorialDelNegocio historial;
    private final EventosDeCuentas eventos;

    public NegocioServicio(
            CuentaRepositorio cuentas,
            NegocioRepositorio negocios,
            CatalogoServicio catalogos,
            HistorialDelNegocio historial,
            EventosDeCuentas eventos) {
        this.cuentas = cuentas;
        this.negocios = negocios;
        this.catalogos = catalogos;
        this.historial = historial;
        this.eventos = eventos;
    }

    public MiNegocio verMiNegocio(long cuentaId) {
        Cuenta cuenta = cuentaDeEmpleador(cuentaId);
        NegocioRepositorio.PerfilGuardado perfil = negocios.buscarPerfil(cuentaId).orElse(null);
        return armarMiNegocio(cuenta, perfil);
    }

    @Transactional
    public MiNegocio guardarMiNegocio(long cuentaId, NegocioEditable datos) {
        Cuenta cuenta = cuentaDeEmpleador(cuentaId);
        Catalogos listas = catalogos.consultarCatalogos();
        ReglasDePerfilNegocio.PerfilValidado validado = ReglasDePerfilNegocio.validar(
                datos,
                Set.copyOf(listas.tiposDeNegocio()),
                listas.barrios().stream()
                        .map(Catalogos.Barrio::nombre)
                        .collect(Collectors.toSet()));

        NegocioRepositorio.PerfilGuardado actual = negocios.buscarPerfil(cuentaId).orElse(null);
        EstadoDeRevision identidad = ReglasDePerfilNegocio.siguienteRevision(
                actual == null ? EstadoDeRevision.NO_PEDIDA : actual.revisionIdentidad(),
                validado.pideRevisionDe().contains("IDENTIDAD"));
        EstadoDeRevision direccion = ReglasDePerfilNegocio.siguienteRevision(
                actual == null ? EstadoDeRevision.NO_PEDIDA : actual.revisionDireccion(),
                validado.pideRevisionDe().contains("DIRECCION"));

        negocios.guardarPerfil(cuentaId, validado, identidad, direccion);
        eventos.encolarPerfilActualizado(cuentaId, Rol.EMPLEADOR);
        NegocioRepositorio.PerfilGuardado guardado = negocios.buscarPerfil(cuentaId)
                .orElseThrow(NegocioServicio::noExiste);
        return armarMiNegocio(cuenta, guardado);
    }

    /** Perfil público: cualquier cuenta autenticada lo ve, sin dirección exacta ni correo. */
    public Negocio verNegocio(long negocioId) {
        NegocioRepositorio.PerfilGuardado perfil = negocios.buscarPerfil(negocioId)
                .orElseThrow(NegocioServicio::noExiste);
        return armarNegocio(negocioId, perfil);
    }

    private Cuenta cuentaDeEmpleador(long cuentaId) {
        Cuenta cuenta = cuentas.buscarPorId(cuentaId)
                .orElseThrow(NegocioServicio::noExiste);
        if (cuenta.rol() != Rol.EMPLEADOR) {
            throw new ErrorDeNegocio(CodigoDeError.SIN_PERMISO, "Esta acción no te corresponde.");
        }
        return cuenta;
    }

    private MiNegocio armarMiNegocio(Cuenta cuenta, NegocioRepositorio.PerfilGuardado perfil) {
        if (perfil == null) {
            return new MiNegocio(
                    cuenta.id(), cuenta.rol(), cuenta.nombre(), cuenta.correo(),
                    cuenta.correoVerificado(), null, null);
        }
        return new MiNegocio(
                cuenta.id(), cuenta.rol(), cuenta.nombre(), cuenta.correo(),
                cuenta.correoVerificado(), armarNegocio(cuenta.id(), perfil), perfil.direccion());
    }

    private Negocio armarNegocio(long negocioId, NegocioRepositorio.PerfilGuardado perfil) {
        return new Negocio(
                negocioId,
                perfil.nombreNegocio(),
                perfil.tipo(),
                perfil.barrio(),
                perfil.buscaAyudaEn(),
                perfil.estilos(),
                perfil.promesas(),
                perfil.responsable(),
                perfil.fotoUrl(),
                perfil.desde(),
                historial.estudiantesQueTrabajaron(negocioId),
                new Seguridad(
                        perfil.correoVerificado(),
                        perfil.revisionIdentidad(),
                        perfil.revisionDireccion()),
                historial.notaDelNegocio(negocioId));
    }

    private static ErrorDeNegocio noExiste() {
        return new ErrorDeNegocio(CodigoDeError.NO_EXISTE, "No encontramos lo que buscas.");
    }
}
