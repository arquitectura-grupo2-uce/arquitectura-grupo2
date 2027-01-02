package ec.edu.uce.camello.ofertas;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import ec.edu.uce.camello.dominio.ofertas.Oferta;

public interface OfertaRepositorio {

    List<Oferta> consultarPublicadas();

    Optional<Oferta> buscarPorId(long ofertaId);

    List<Oferta> buscarPorIds(Collection<Long> ofertaIds);

    List<Long> idsDelNegocio(long negocioId);

    long crear(long negocioId, ReglasDeOferta.OfertaValidada datos);

    List<Oferta> listarDelNegocio(long negocioId, int pagina, int tamano);

    int contarDelNegocio(long negocioId);

    /** Guarda la nueva foto de forma atómica y devuelve la ruta anterior si existía. */
    Optional<String> cambiarFoto(long ofertaId, String nuevaFotoUrl);

    void cambiarEstado(long ofertaId, String estado);
}
