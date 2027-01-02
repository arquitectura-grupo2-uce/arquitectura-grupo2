package ec.edu.uce.camello.cuentas;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import ec.edu.uce.camello.cuentas.dominio.ReglasDeSesion;

/** Acceso a la tabla sesion. */
@Repository
class SesionRepositorio {

    private final JdbcTemplate jdbcTemplate;

    public SesionRepositorio(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** Reserva el id antes de insertar para poder firmar el token de renovación con su sesión. */
    public long reservarId() {
        Long id = jdbcTemplate.queryForObject(
                "SELECT nextval(pg_get_serial_sequence('cuentas.sesion', 'id'))", Long.class);
        if (id == null) {
            throw new IllegalStateException("No se pudo reservar el id de la sesión.");
        }
        return id;
    }

    public void crear(
            long id, long cuentaId, String tokenRenovacionHash, Instant creadaEn, Instant venceEn) {
        jdbcTemplate.update("""
                INSERT INTO cuentas.sesion (id, cuenta_id, token_renovacion_hash, creada_en, vence_en)
                VALUES (?, ?, ?, ?, ?)
                """, id, cuentaId, tokenRenovacionHash, enBase(creadaEn), enBase(venceEn));
    }

    public Optional<ReglasDeSesion.SesionGuardada> buscarPorId(long sesionId) {
        return buscar(sesionId, false);
    }

    public Optional<ReglasDeSesion.SesionGuardada> buscarParaActualizar(long sesionId) {
        return buscar(sesionId, true);
    }

    public void registrarRenovacion(long sesionId, String tokenRenovacionHash, Instant venceEn) {
        jdbcTemplate.update("""
                UPDATE cuentas.sesion
                SET token_renovacion_hash = ?, vence_en = ?
                WHERE id = ? AND cerrada_en IS NULL
                """, tokenRenovacionHash, enBase(venceEn), sesionId);
    }

    public void cerrar(long sesionId, Instant ahora) {
        jdbcTemplate.update("""
                UPDATE cuentas.sesion
                SET cerrada_en = ?
                WHERE id = ? AND cerrada_en IS NULL
                """, enBase(ahora), sesionId);
    }

    /** Anula el token de renovación sin cerrar el token de acceso, que vence por su cuenta. */
    public void revocarRenovacion(long sesionId, String marcador) {
        jdbcTemplate.update("""
                UPDATE cuentas.sesion
                SET token_renovacion_hash = ?
                WHERE id = ? AND cerrada_en IS NULL
                """, marcador, sesionId);
    }

    private Optional<ReglasDeSesion.SesionGuardada> buscar(long sesionId, boolean bloquear) {
        String consulta = """
                SELECT id, cuenta_id, token_renovacion_hash, creada_en, vence_en, cerrada_en
                FROM cuentas.sesion
                WHERE id = ?
                """ + (bloquear ? " FOR UPDATE" : "");
        return jdbcTemplate.query(consulta, (fila, numero) -> new ReglasDeSesion.SesionGuardada(
                fila.getLong("id"),
                fila.getLong("cuenta_id"),
                fila.getString("token_renovacion_hash"),
                fila.getObject("creada_en", OffsetDateTime.class).toInstant(),
                fila.getObject("vence_en", OffsetDateTime.class).toInstant(),
                instante(fila.getObject("cerrada_en", OffsetDateTime.class))), sesionId)
                .stream().findFirst();
    }

    private static OffsetDateTime enBase(Instant instante) {
        return OffsetDateTime.ofInstant(instante, ZoneOffset.UTC);
    }

    private static Instant instante(OffsetDateTime valor) {
        return valor == null ? null : valor.toInstant();
    }
}
