package ec.edu.uce.camello.adaptador.salida.persistencia;

import java.util.Set;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.GuardadosRepositorio;

@Repository
public class GuardadosRepositorioJdbc implements GuardadosRepositorio {

    private final JdbcTemplate jdbcTemplate;

    public GuardadosRepositorioJdbc(@Qualifier("jdbcEmparejamiento") JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void guardar(long estudianteId, long ofertaId) {
        jdbcTemplate.update("""
                INSERT INTO oferta_guardada (estudiante_id, oferta_id)
                VALUES (?, ?)
                ON CONFLICT (estudiante_id, oferta_id) DO NOTHING
                """, estudianteId, ofertaId);
    }

    @Override
    public void quitar(long estudianteId, long ofertaId) {
        jdbcTemplate.update("""
                DELETE FROM oferta_guardada
                WHERE estudiante_id = ? AND oferta_id = ?
                """, estudianteId, ofertaId);
    }

    @Override
    public Set<Long> guardadasPor(long estudianteId) {
        return Set.copyOf(jdbcTemplate.queryForList("""
                SELECT oferta_id
                FROM oferta_guardada
                WHERE estudiante_id = ?
                """, Long.class, estudianteId));
    }
}
