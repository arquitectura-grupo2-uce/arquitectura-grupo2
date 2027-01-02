package ec.edu.uce.camello.adaptador.salida.persistencia;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.OcupacionRepositorio;
import ec.edu.uce.camello.dominio.emparejamiento.Bloque;
import ec.edu.uce.camello.dominio.emparejamiento.Dia;
import ec.edu.uce.camello.dominio.emparejamiento.Ocupacion;
import ec.edu.uce.camello.dominio.emparejamiento.TipoDeOcupacion;
import ec.edu.uce.camello.dominio.ofertas.Turno;

@Repository
public class OcupacionRepositorioJdbc implements OcupacionRepositorio {

    private final JdbcTemplate jdbcTemplate;

    public OcupacionRepositorioJdbc(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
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

    /** Si dos negocios aceptan a la vez al mismo estudiante, el segundo espera y revisa de nuevo. */
    @Override
    public void bloquearSemanaDe(long estudianteId) {
        jdbcTemplate.queryForList("SELECT pg_advisory_xact_lock(?)", estudianteId);
    }

    @Override
    public void ocupar(long estudianteId, long trabajoId, String titulo, Turno turno) {
        jdbcTemplate.update("""
                INSERT INTO bloque_ocupado (
                    estudiante_id, trabajo_id, titulo, tipo_turno, dia, fecha, desde, hasta
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, estudianteId, trabajoId, titulo, turno.tipo(), turno.dia(), turno.fecha(),
                turno.desde(), turno.hasta());
    }

    @Override
    public void liberar(long trabajoId) {
        jdbcTemplate.update("DELETE FROM bloque_ocupado WHERE trabajo_id = ?", trabajoId);
    }
}
