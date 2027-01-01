package ec.edu.uce.camello.adaptador.salida.persistencia;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.PostulacionRepositorio;
import ec.edu.uce.camello.dominio.emparejamiento.Afinidad;
import ec.edu.uce.camello.dominio.errores.CodigoDeError;
import ec.edu.uce.camello.dominio.errores.ErrorDeNegocio;
import ec.edu.uce.camello.dominio.postulaciones.EstadoDePostulacion;
import ec.edu.uce.camello.dominio.postulaciones.Postulacion;

@Repository
public class PostulacionRepositorioJdbc implements PostulacionRepositorio {

    private static final String CONSULTA = """
            SELECT id, oferta_id, estudiante_id, estado, afinidad_habilidades, afinidad_experiencia,
                   afinidad_cercania, afinidad_gustos, enviada_en
            FROM postulacion
            """;

    private final JdbcTemplate jdbcTemplate;

    public PostulacionRepositorioJdbc(@Qualifier("jdbcPostulaciones") JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public long crear(long ofertaId, long estudianteId, Afinidad afinidad) {
        try {
            return jdbcTemplate.queryForObject("""
                    INSERT INTO postulacion (
                        oferta_id, estudiante_id, afinidad_total, afinidad_habilidades,
                        afinidad_experiencia, afinidad_cercania, afinidad_gustos
                    )
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    RETURNING id
                    """, Long.class, ofertaId, estudianteId, afinidad.total(), afinidad.habilidades(),
                    afinidad.experiencia(), afinidad.cercania(), afinidad.gustos());
        } catch (DuplicateKeyException error) {
            throw new ErrorDeNegocio(CodigoDeError.YA_POSTULASTE, "Ya postulaste a este trabajo.");
        }
    }

    @Override
    public boolean yaPostulo(long ofertaId, long estudianteId) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject("""
                SELECT EXISTS (
                    SELECT 1 FROM postulacion WHERE oferta_id = ? AND estudiante_id = ?
                )
                """, Boolean.class, ofertaId, estudianteId));
    }

    @Override
    public boolean tieneAceptada(long ofertaId) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject("""
                SELECT EXISTS (
                    SELECT 1 FROM postulacion WHERE oferta_id = ? AND estado = 'ACEPTADA'
                )
                """, Boolean.class, ofertaId));
    }

    @Override
    public Optional<Postulacion> buscarPorId(long postulacionId) {
        return jdbcTemplate.query(CONSULTA + "WHERE id = ?", this::leerPostulacion, postulacionId)
                .stream().findFirst();
    }

    @Override
    public List<Postulacion> enviadasPor(long estudianteId) {
        return jdbcTemplate.query(CONSULTA + "WHERE estudiante_id = ? ORDER BY enviada_en DESC, id DESC",
                this::leerPostulacion, estudianteId);
    }

    @Override
    public List<Postulacion> recibidasEn(long ofertaId) {
        return jdbcTemplate.query(CONSULTA + "WHERE oferta_id = ? ORDER BY afinidad_total DESC, id",
                this::leerPostulacion, ofertaId);
    }

    @Override
    public void cambiarEstado(long postulacionId, EstadoDePostulacion estado) {
        jdbcTemplate.update("UPDATE postulacion SET estado = ? WHERE id = ?", estado.name(), postulacionId);
    }

    private Postulacion leerPostulacion(ResultSet fila, int numero) throws SQLException {
        return new Postulacion(
                fila.getLong("id"),
                fila.getLong("oferta_id"),
                fila.getLong("estudiante_id"),
                EstadoDePostulacion.valueOf(fila.getString("estado")),
                new Afinidad(
                        fila.getInt("afinidad_habilidades"),
                        fila.getInt("afinidad_experiencia"),
                        fila.getInt("afinidad_cercania"),
                        fila.getInt("afinidad_gustos")),
                fila.getObject("enviada_en", OffsetDateTime.class).toInstant());
    }
}
