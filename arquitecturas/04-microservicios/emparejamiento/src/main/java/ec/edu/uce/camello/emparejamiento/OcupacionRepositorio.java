package ec.edu.uce.camello.emparejamiento;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import ec.edu.uce.camello.ofertas.Turno;

@Repository
public class OcupacionRepositorio {

    private final JdbcTemplate jdbcTemplate;

    public OcupacionRepositorio(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Ocupacion> trabajosDe(long estudianteId) {
        return jdbcTemplate.query("""
                SELECT titulo, dia, fecha, desde, hasta
                FROM bloque_ocupado
                WHERE estudiante_id = ?
                """, (fila, numero) -> {
            LocalDate fecha = fila.getObject("fecha", LocalDate.class);
            LocalTime desde = fila.getObject("desde", LocalTime.class);
            LocalTime hasta = fila.getObject("hasta", LocalTime.class);
            Bloque bloque = fecha != null
                    ? new Bloque(fecha, desde, hasta)
                    : new Bloque(Dia.valueOf(fila.getString("dia")).deLaSemana(), desde, hasta);
            return new Ocupacion(TipoDeOcupacion.TRABAJO, fila.getString("titulo"), bloque);
        }, estudianteId);
    }

    public boolean estaOcupado(long trabajoId) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject("""
                SELECT EXISTS (
                    SELECT 1 FROM bloque_ocupado WHERE trabajo_id = ?
                )
                """, Boolean.class, trabajoId));
    }

    public void ocupar(long estudianteId, long trabajoId, String titulo, Turno turno) {
        if (estaOcupado(trabajoId)) {
            return;
        }
        try {
            jdbcTemplate.update("""
                    INSERT INTO bloque_ocupado (
                        estudiante_id, trabajo_id, titulo, tipo_turno, dia, fecha, desde, hasta
                    )
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """, estudianteId, trabajoId, titulo, turno.tipo(), turno.dia(), turno.fecha(),
                    turno.desde(), turno.hasta());
        } catch (DuplicateKeyException yaOcupado) {
            // Otra entrega del mismo trabajo llegó a la vez; el bloqueo ya está puesto.
        }
    }

    public void liberar(long trabajoId) {
        jdbcTemplate.update("DELETE FROM bloque_ocupado WHERE trabajo_id = ?", trabajoId);
    }
}
