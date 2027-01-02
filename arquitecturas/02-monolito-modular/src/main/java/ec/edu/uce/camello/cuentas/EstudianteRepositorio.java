package ec.edu.uce.camello.cuentas;

import java.sql.Time;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import ec.edu.uce.camello.cuentas.dominio.ReglasDePerfilEstudiante;

/** Acceso a las tablas del perfil del estudiante: estudiante, clase, estudiante_habilidad y eleccion. */
@Repository
class EstudianteRepositorio {

    private final JdbcTemplate jdbcTemplate;

    public EstudianteRepositorio(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public record PerfilGuardado(
            String carrera,
            int semestre,
            LocalDate fechaNacimiento,
            String sector,
            List<String> habilidades,
            List<ClaseDelEstudiante> clases,
            List<String> elecciones) {
    }

    public Optional<PerfilGuardado> buscarPerfil(long estudianteId) {
        List<DatosBase> bases = jdbcTemplate.query("""
                SELECT carrera, semestre, fecha_nacimiento, sector
                FROM cuentas.estudiante
                WHERE cuenta_id = ? AND carrera IS NOT NULL
                """, (fila, numero) -> new DatosBase(
                fila.getString("carrera"),
                fila.getInt("semestre"),
                fila.getObject("fecha_nacimiento", LocalDate.class),
                fila.getString("sector")), estudianteId);
        if (bases.isEmpty()) {
            return Optional.empty();
        }
        DatosBase base = bases.getFirst();
        return Optional.of(new PerfilGuardado(
                base.carrera(),
                base.semestre(),
                base.fechaNacimiento(),
                base.sector(),
                habilidadesDe(estudianteId),
                clasesDe(estudianteId),
                eleccionesDe(estudianteId)));
    }

    /** Reemplaza el perfil completo; el servicio lo llama dentro de una transacción. */
    public void guardarPerfil(long estudianteId, ReglasDePerfilEstudiante.PerfilValidado perfil) {
        jdbcTemplate.update("""
                UPDATE cuentas.estudiante
                SET carrera = ?, semestre = ?, fecha_nacimiento = ?, sector = ?
                WHERE cuenta_id = ?
                """, perfil.carrera(), perfil.semestre(), perfil.fechaNacimiento(),
                perfil.sector(), estudianteId);

        jdbcTemplate.update("DELETE FROM cuentas.clase WHERE estudiante_id = ?", estudianteId);
        jdbcTemplate.update("DELETE FROM cuentas.estudiante_habilidad WHERE estudiante_id = ?", estudianteId);
        jdbcTemplate.update("DELETE FROM cuentas.eleccion WHERE estudiante_id = ?", estudianteId);

        List<String> habilidades = perfil.habilidades();
        for (int i = 0; i < habilidades.size(); i++) {
            jdbcTemplate.update("""
                    INSERT INTO cuentas.estudiante_habilidad (estudiante_id, habilidad, orden)
                    VALUES (?, ?, ?)
                    """, estudianteId, habilidades.get(i), i + 1);
        }
        for (ClaseDelEstudiante clase : perfil.clases()) {
            jdbcTemplate.update("""
                    INSERT INTO cuentas.clase (estudiante_id, dia, desde, hasta, materia)
                    VALUES (?, ?, ?, ?, ?)
                    """, estudianteId, clase.dia(), Time.valueOf(clase.desde()),
                    Time.valueOf(clase.hasta()), clase.materia());
        }
        List<String> elecciones = perfil.elecciones();
        for (int i = 0; i < elecciones.size(); i++) {
            jdbcTemplate.update("""
                    INSERT INTO cuentas.eleccion (estudiante_id, ronda, gusto)
                    VALUES (?, ?, ?)
                    """, estudianteId, i + 1, elecciones.get(i));
        }
    }

    private List<String> habilidadesDe(long estudianteId) {
        return jdbcTemplate.queryForList("""
                SELECT habilidad
                FROM cuentas.estudiante_habilidad
                WHERE estudiante_id = ?
                ORDER BY orden
                """, String.class, estudianteId);
    }

    private List<ClaseDelEstudiante> clasesDe(long estudianteId) {
        return jdbcTemplate.query("""
                SELECT dia, desde, hasta, materia
                FROM cuentas.clase
                WHERE estudiante_id = ?
                ORDER BY id
                """, (fila, numero) -> new ClaseDelEstudiante(
                fila.getString("dia"),
                fila.getObject("desde", LocalTime.class),
                fila.getObject("hasta", LocalTime.class),
                fila.getString("materia")), estudianteId);
    }

    private List<String> eleccionesDe(long estudianteId) {
        return jdbcTemplate.queryForList("""
                SELECT gusto
                FROM cuentas.eleccion
                WHERE estudiante_id = ?
                ORDER BY ronda
                """, String.class, estudianteId);
    }

    private record DatosBase(
            String carrera, int semestre, LocalDate fechaNacimiento, String sector) {
    }
}
