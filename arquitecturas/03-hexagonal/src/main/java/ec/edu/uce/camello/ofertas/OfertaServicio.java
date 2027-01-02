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

import ec.edu.uce.camello.catalogos.CatalogoServicio;
import ec.edu.uce.camello.cuentas.AlmacenDeFotos;
import ec.edu.uce.camello.cuentas.ArchivoDeFoto;
import ec.edu.uce.camello.cuentas.ConsultaDeCuentasServicio;
import ec.edu.uce.camello.cuentas.DatosDelLocal;
import ec.edu.uce.camello.dominio.catalogos.Catalogos;
import ec.edu.uce.camello.dominio.cuentas.Rol;
import ec.edu.uce.camello.dominio.errores.CodigoDeError;
import ec.edu.uce.camello.dominio.errores.ErrorDeNegocio;
import ec.edu.uce.camello.dominio.ofertas.Oferta;

@Service
public class OfertaServicio {

    private static final ZoneId HORA_OFICIAL = ZoneId.of("America/Guayaquil");

    private final OfertaRepositorio ofertas;
    private final ConsultaDeCuentasServicio cuentas;
    private final CatalogoServicio catalogos;
    private final AlmacenDeFotos fotos;
    private final CacheDeOfertas cache;
    private final Clock reloj;

    public OfertaServicio(
            OfertaRepositorio ofertas,
            ConsultaDeCuentasServicio cuentas,
            CatalogoServicio catalogos,
            AlmacenDeFotos fotos,
            CacheDeOfertas cache,
            Clock reloj) {
        this.ofertas = ofertas;
        this.cuentas = cuentas;
        this.catalogos = catalogos;
        this.fotos = fotos;
        this.cache = cache;
        this.reloj = reloj;
    }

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
        cache.invalidarPublicadas();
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

    public Oferta guardarFoto(long negocioId, long ofertaId, ArchivoDeFoto archivo) {
        exigirEmpleador(negocioId);
        Oferta oferta = buscarOferta(ofertaId);
        if (oferta.negocioId() != negocioId) {
            throw new ErrorDeNegocio(CodigoDeError.SIN_PERMISO, "Esta acción no te corresponde.");
        }
        String extension = ReglasDeOferta.validarFoto(
                archivo == null ? null : archivo.tipoContenido(),
                archivo == null ? 0 : archivo.pesoEnBytes(),
                archivo == null ? null : archivo.contenido());
        String nuevaFotoUrl = fotos.guardar(archivo.contenido(), extension);
        try {
            ofertas.actualizarFoto(ofertaId, nuevaFotoUrl);
        } catch (RuntimeException error) {
            fotos.eliminar(nuevaFotoUrl);
            throw error;
        }
        cache.invalidarPublicadas();
        fotos.eliminar(oferta.fotoUrl());
        return oferta.conFoto(nuevaFotoUrl);
    }

    public List<Oferta> consultarPublicadas() {
        // En caché solo va lo que sale de MongoDB, sin el local: si se guardara enriquecida,
        // un cambio de nombre o barrio del negocio no se vería hasta que venza el TTL.
        List<Oferta> publicadas = cache.leerPublicadas().orElseGet(() -> {
            List<Oferta> desdeMongo = ofertas.consultarPublicadas();
            cache.guardarPublicadas(desdeMongo);
            return desdeMongo;
        });
        return enriquecerConLocales(publicadas);
    }

    public Oferta buscarOferta(long ofertaId) {
        Oferta oferta = ofertas.buscarPorId(ofertaId)
                .orElseThrow(OfertaServicio::noExiste);
        DatosDelLocal local = cuentas.buscarLocal(oferta.negocioId())
                .orElseThrow(OfertaServicio::noExiste);
        return oferta.conNegocio(local.nombre(), local.barrio());
    }

    public Map<Long, Oferta> buscarOfertas(Collection<Long> ofertaIds) {
        if (ofertaIds == null || ofertaIds.isEmpty()) {
            return Map.of();
        }
        List<Oferta> encontradas = ofertas.buscarPorIds(ofertaIds);
        return enriquecerConLocales(encontradas).stream()
                .collect(toMap(Oferta::id, oferta -> oferta));
    }

    public List<Long> idsDelNegocio(long negocioId) {
        return ofertas.idsDelNegocio(negocioId);
    }

    public void cerrarOferta(long ofertaId) {
        ofertas.cambiarEstado(ofertaId, Oferta.CERRADA);
        cache.invalidarPublicadas();
    }

    public void reabrirOferta(long ofertaId) {
        ofertas.cambiarEstado(ofertaId, Oferta.PUBLICADA);
        cache.invalidarPublicadas();
    }

    private List<Oferta> enriquecerConLocales(List<Oferta> lista) {
        if (lista.isEmpty()) {
            return List.of();
        }
        Set<Long> negocioIds = lista.stream().map(Oferta::negocioId).collect(toSet());
        Map<Long, DatosDelLocal> locales = cuentas.buscarLocales(negocioIds);
        return lista.stream()
                .filter(oferta -> locales.containsKey(oferta.negocioId()))
                .map(oferta -> completar(oferta, locales))
                .toList();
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
