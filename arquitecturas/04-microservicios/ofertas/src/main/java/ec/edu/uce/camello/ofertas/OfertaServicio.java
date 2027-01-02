package ec.edu.uce.camello.ofertas;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import ec.edu.uce.camello.clientes.CuentasRemotas;
import ec.edu.uce.camello.cuentas.DatosDelLocal;
import ec.edu.uce.camello.cuentas.dominio.Rol;
import ec.edu.uce.camello.errores.CodigoDeError;
import ec.edu.uce.camello.errores.ErrorDeNegocio;
import ec.edu.uce.camello.eventos.EventosDeOfertas;

@Service
public class OfertaServicio {

    private static final ZoneId HORA_OFICIAL = ZoneId.of("America/Guayaquil");

    private final OfertaRepositorio ofertas;
    private final CuentasRemotas cuentas;
    private final AlmacenDeFotos almacen;
    private final EventosDeOfertas eventos;
    private final TransactionTemplate transacciones;
    private final Clock reloj;

    public OfertaServicio(
            OfertaRepositorio ofertas,
            CuentasRemotas cuentas,
            AlmacenDeFotos almacen,
            EventosDeOfertas eventos,
            TransactionTemplate transacciones,
            Clock reloj) {
        this.ofertas = ofertas;
        this.cuentas = cuentas;
        this.almacen = almacen;
        this.eventos = eventos;
        this.transacciones = transacciones;
        this.reloj = reloj;
    }

    public Oferta publicar(long negocioId, OfertaNueva datos) {
        exigirEmpleador(negocioId);
        DatosDelLocal local = cuentas.buscarLocal(negocioId).orElseThrow(OfertaServicio::perfilIncompleto);
        Set<String> categorias = ofertas.categoriasValidas();
        ReglasDeOferta.OfertaValidada validada = ReglasDeOferta.validar(
                datos, categorias, LocalDate.now(reloj.withZone(HORA_OFICIAL)));

        Oferta creada = transacciones.execute(estado -> {
            long ofertaId = ofertas.crear(negocioId, validada);
            Oferta nueva = ofertas.buscarPorId(ofertaId)
                    .orElseThrow(() -> new IllegalStateException("No se encontró la oferta recién creada."));
            eventos.encolarOfertaPublicada(nueva.id(), negocioId, nueva.categoria());
            return nueva;
        });
        if (creada == null) {
            throw new IllegalStateException("No se pudo crear la oferta.");
        }
        return creada.conNegocio(local.nombre(), local.barrio());
    }

    public PaginaDeOfertas listarMisOfertas(long negocioId, int pagina, int tamano) {
        exigirEmpleador(negocioId);
        int total = ofertas.contarDelNegocio(negocioId);
        if (total == 0) {
            return new PaginaDeOfertas(pagina, tamano, 0, List.of());
        }
        DatosDelLocal local = cuentas.buscarLocal(negocioId).orElse(null);
        List<Oferta> elementos = ofertas.listarDelNegocio(negocioId, pagina, tamano).stream()
                .map(oferta -> local == null
                        ? oferta
                        : oferta.conNegocio(local.nombre(), local.barrio()))
                .toList();
        return new PaginaDeOfertas(pagina, tamano, total, elementos);
    }

    public Oferta guardarFoto(long negocioId, long ofertaId, ArchivoDeFoto archivo) {
        exigirEmpleador(negocioId);
        DatosDelLocal local = cuentas.buscarLocal(negocioId).orElse(null);
        return transacciones.execute(estado -> {
            ofertas.bloquear(ofertaId);
            Oferta oferta = ofertas.buscarPorId(ofertaId).orElseThrow(OfertaServicio::noExiste);
            if (oferta.negocioId() != negocioId) {
                throw new ErrorDeNegocio(CodigoDeError.SIN_PERMISO, "Esta acción no te corresponde.");
            }
            String extension = ReglasDeOferta.validarFoto(
                    archivo == null ? null : archivo.tipoContenido(),
                    archivo == null ? 0 : archivo.pesoEnBytes(),
                    archivo == null ? null : archivo.contenido());
            String nuevaFotoUrl = almacen.guardar(archivo.contenido(), extension);
            try {
                ofertas.actualizarFoto(ofertaId, nuevaFotoUrl);
            } catch (RuntimeException error) {
                almacen.eliminar(nuevaFotoUrl);
                throw error;
            }
            almacen.eliminar(oferta.fotoUrl());
            Oferta completa = local == null
                    ? oferta
                    : oferta.conNegocio(local.nombre(), local.barrio());
            return completa.conFoto(nuevaFotoUrl);
        });
    }

    public List<Oferta> consultarPublicadas() {
        Map<Long, DatosDelLocal> locales = cuentas.consultarLocales();
        return ofertas.consultarPublicadas().stream()
                .filter(oferta -> locales.containsKey(oferta.negocioId()))
                .map(oferta -> completar(oferta, locales))
                .toList();
    }

    public Oferta buscarOferta(long ofertaId) {
        Oferta oferta = ofertas.buscarPorId(ofertaId).orElseThrow(OfertaServicio::noExiste);
        DatosDelLocal local = cuentas.buscarLocal(oferta.negocioId()).orElseThrow(OfertaServicio::noExiste);
        return oferta.conNegocio(local.nombre(), local.barrio());
    }

    public List<Oferta> buscarOfertas(Collection<Long> ofertaIds) {
        if (ofertaIds == null || ofertaIds.isEmpty()) {
            return List.of();
        }
        Map<Long, DatosDelLocal> locales = cuentas.consultarLocales();
        return ofertas.buscarPorIds(ofertaIds).stream()
                .filter(oferta -> locales.containsKey(oferta.negocioId()))
                .map(oferta -> completar(oferta, locales))
                .toList();
    }

    public List<Long> idsDelNegocio(long negocioId) {
        return ofertas.idsDelNegocio(negocioId);
    }

    public void cerrarOferta(long ofertaId) {
        ofertas.cambiarEstado(ofertaId, Oferta.CERRADA);
    }

    public void reabrirOferta(long ofertaId) {
        ofertas.cambiarEstado(ofertaId, Oferta.PUBLICADA);
    }

    private void exigirEmpleador(long cuentaId) {
        if (cuentas.buscarRol(cuentaId) != Rol.EMPLEADOR) {
            throw new ErrorDeNegocio(CodigoDeError.SIN_PERMISO, "Esta acción no te corresponde.");
        }
    }

    private static ErrorDeNegocio perfilIncompleto() {
        return new ErrorDeNegocio(CodigoDeError.PERFIL_INCOMPLETO, "Completa tu perfil para seguir.");
    }

    private static ErrorDeNegocio noExiste() {
        return new ErrorDeNegocio(CodigoDeError.NO_EXISTE, "No encontramos lo que buscas.");
    }

    private static Oferta completar(Oferta oferta, Map<Long, DatosDelLocal> locales) {
        DatosDelLocal local = locales.get(oferta.negocioId());
        return oferta.conNegocio(local.nombre(), local.barrio());
    }
}
