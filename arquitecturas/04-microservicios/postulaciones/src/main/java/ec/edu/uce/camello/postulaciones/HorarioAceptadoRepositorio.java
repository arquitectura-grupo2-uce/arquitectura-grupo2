package ec.edu.uce.camello.postulaciones;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import ec.edu.uce.camello.ofertas.Turno;

/**
 * Tabla horario_aceptado: guarda el turno de los trabajos aceptados para
 * detectar choques en la base de Postulaciones aunque el evento todavía no
 * haya llegado a Emparejamiento. Los trabajos terminados ya no ocupan horario.
 */
@Repository
public class HorarioAceptadoRepositorio {

    private final JdbcTemplate jdbcTemplate;

    public HorarioAceptadoRepositorio(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void guardar(long trabajoId, long estudianteId, Turno turno) {
        jdbcTemplate.update("""
                INSERT INTO horario_aceptado (
                    trabajo_id, estudiante_id, tipo_turno, dia, fecha, desde, hasta
                )
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, trabajoId, estudianteId, turno.tipo(), turno.dia(), turno.fecha(),
                turno.desde(), turno.hasta());
    }

    /** Turnos de los trabajos aceptados del estudiante que todavía no terminan. */
    public List<Turno> ocupadosPor(long estudianteId) {
        return jdbcTemplate.query("""
                SELECT h.tipo_turno, h.dia, h.fecha, h.desde, h.hasta
                FROM horario_aceptado h
                JOIN trabajo t ON t.id = h.trabajo_id
                WHERE h.estudiante_id = ? AND t.estado <> 'TERMINADO'
                """, (fila, numero) -> new Turno(
                fila.getString("tipo_turno"),
                fila.getString("dia"),
                fila.getObject("fecha", LocalDate.class),
                fila.getObject("desde", LocalTime.class),
                fila.getObject("hasta", LocalTime.class)), estudianteId);
    }
}
