package ec.edu.uce.camello.ofertas;

import static java.util.stream.Collectors.toMap;
import static java.util.stream.Collectors.toSet;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ec.edu.uce.camello.catalogos.CatalogoServicio;
import ec.edu.uce.camello.catalogos.Catalogos;
import ec.edu.uce.camello.cuentas.ArchivoDeFoto;
import ec.edu.uce.camello.cuentas.CuentasApi;
import ec.edu.uce.camello.cuentas.DatosDelLocal;
import ec.edu.uce.camello.cuentas.dominio.Rol;
import ec.edu.uce.camello.errores.CodigoDeError;
import ec.edu.uce.camello.errores.ErrorDeNegocio;

@Service
class OfertaServicio implements OfertasApi {

    private static final ZoneId HORA_OFICIAL = ZoneId.of("America/Guayaquil");

    private final OfertaRepositorio ofertas;
    private final CuentasApi cuentas;
    private final CatalogoServicio catalogos;
    private final Clock reloj;

    public OfertaServicio(
            OfertaRepositorio ofertas,
            CuentasApi cuentas,
            CatalogoServicio catalogos,
            Clock reloj) {
        this.ofertas = ofertas;
        this.cuentas = cuentas;
        this.catalogos = catalogos;
        this.reloj = reloj;
    }

    @Transactional
    public Oferta publicar(long negocioId, OfertaNueva datos) {
        exigirEmpleador(negocioId);
        DatosDelLocal local = cuentas.buscarLocal(negocioId).orElseThrow(OfertaServicio::perfilIncompleto);
        Catalogos listas = catalogos.consultarCatalogos();
        Set<String> categorias = listas.categorias().stream()
                .map(Catalogos.Categoria::codigo)
                .collect(toSet());
        ReglasDeOferta.OfertaValidada validada = ReglasDeOferta.validar(
                datos, categorias, LocalDate.now(reloj.withZone(HORA_OFICIAL)));

        long ofertaId = ofertas.crear(negocioId, validada);
        Oferta creada = ofertas.buscarPorId(ofertaId)
                .orElseThrow(() -> new IllegalStateException("No se encontró la oferta recién creada."));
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

    @Transactional
    public Oferta guardarFoto(long negocioId, long ofertaId, ArchivoDeFoto archivo) {
        exigirEmpleador(negocioId);
        Oferta oferta = buscarOfertaParaCambiar(ofertaId);
        if (oferta.negocioId() != negocioId) {
            throw new ErrorDeNegocio(CodigoDeError.SIN_PERMISO, "Esta acción no te corresponde.");
        }
        String extension = ReglasDeOferta.validarFoto(
                archivo == null ? null : archivo.tipoContenido(),
                archivo == null ? 0 : archivo.pesoEnBytes(),
                archivo == null ? null : archivo.contenido());
        String nuevaFotoUrl = cuentas.guardarFoto(archivo.contenido(), extension);
        try {
            ofertas.actualizarFoto(ofertaId, nuevaFotoUrl);
        } catch (RuntimeException error) {
            cuentas.eliminarFoto(nuevaFotoUrl);
            throw error;
        }
        cuentas.eliminarFoto(oferta.fotoUrl());
        return oferta.conFoto(nuevaFotoUrl);
    }

    @Override
    public List<Oferta> consultarPublicadas() {
        Map<Long, DatosDelLocal> locales = cuentas.consultarLocales();
        return ofertas.consultarPublicadas().stream()
                .filter(oferta -> locales.containsKey(oferta.negocioId()))
                .map(oferta -> completar(oferta, locales))
                .toList();
    }

    @Override
    public Oferta buscarOferta(long ofertaId) {
        Map<Long, DatosDelLocal> locales = cuentas.consultarLocales();
        return ofertas.buscarPorId(ofertaId)
                .filter(oferta -> locales.containsKey(oferta.negocioId()))
                .map(oferta -> completar(oferta, locales))
                .orElseThrow(() -> new ErrorDeNegocio(
                        CodigoDeError.NO_EXISTE, "No encontramos lo que buscas."));
    }

    @Override
    public Map<Long, Oferta> buscarOfertas(Collection<Long> ofertaIds) {
        Map<Long, DatosDelLocal> locales = cuentas.consultarLocales();
        return ofertas.buscarPorIds(ofertaIds).stream()
                .collect(toMap(Oferta::id, oferta -> completar(oferta, locales)));
    }

    @Override
    public List<Long> idsDelNegocio(long negocioId) {
        return ofertas.idsDelNegocio(negocioId);
    }

    @Override
    public Oferta buscarOfertaParaCambiar(long ofertaId) {
        ofertas.bloquear(ofertaId);
        return buscarOferta(ofertaId);
    }

    @Override
    public void cerrarOferta(long ofertaId) {
        ofertas.cambiarEstado(ofertaId, Oferta.CERRADA);
    }

    @Override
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

    private static Oferta completar(Oferta oferta, Map<Long, DatosDelLocal> locales) {
        DatosDelLocal local = locales.get(oferta.negocioId());
        return oferta.conNegocio(local.nombre(), local.barrio());
    }
}
