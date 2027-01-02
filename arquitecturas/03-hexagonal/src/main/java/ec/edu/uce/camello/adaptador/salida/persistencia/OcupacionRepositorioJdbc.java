package ec.edu.uce.camello.adaptador.salida.persistencia;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Qualifier;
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

    public OcupacionRepositorioJdbc(@Qualifier("jdbcEmparejamiento") JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<Ocupacion> trabajosDe(long estudianteId) {
        return jdbcTemplate.query("""
                SELECT titulo, dia, fecha, desde, hasta
                FROM bloque_ocupado
                WHERE estudiante_id = ?
                ORDER BY id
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

    @Override
    public void ocupar(long estudianteId, long trabajoId, String titulo, Turno turno) {
        jdbcTemplate.update("""
                INSERT INTO bloque_ocupado (
                    estudiante_id, trabajo_id, titulo, tipo_turno, dia, fecha, desde, hasta
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (trabajo_id) DO NOTHING
                """, estudianteId, trabajoId, titulo, turno.tipo(), turno.dia(),
                turno.fecha(), turno.desde(), turno.hasta());
    }

    @Override
    public void liberar(long trabajoId) {
        jdbcTemplate.update("DELETE FROM bloque_ocupado WHERE trabajo_id = ?", trabajoId);
    }
}
