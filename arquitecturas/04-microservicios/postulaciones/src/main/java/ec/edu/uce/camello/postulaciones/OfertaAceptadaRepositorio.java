package ec.edu.uce.camello.postulaciones;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Tabla oferta_aceptada: garantiza que una oferta no tenga dos postulaciones
 * aceptadas a la vez mientras el evento cierra la oferta en Ofertas.
 */
@Repository
public class OfertaAceptadaRepositorio {

    private final JdbcTemplate jdbcTemplate;

    public OfertaAceptadaRepositorio(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public boolean estaAceptada(long ofertaId) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject("""
                SELECT EXISTS (
                    SELECT 1 FROM oferta_aceptada WHERE oferta_id = ?
                )
                """, Boolean.class, ofertaId));
    }

    public void ocupar(long ofertaId, long postulacionId) {
        jdbcTemplate.update("""
                INSERT INTO oferta_aceptada (oferta_id, postulacion_id)
                VALUES (?, ?)
                """, ofertaId, postulacionId);
    }

    public void liberar(long postulacionId) {
        jdbcTemplate.update("DELETE FROM oferta_aceptada WHERE postulacion_id = ?", postulacionId);
    }
}
