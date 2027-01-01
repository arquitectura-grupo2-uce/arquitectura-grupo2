package ec.edu.uce.camello.cuentas;

import java.sql.PreparedStatement;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementCreator;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import ec.edu.uce.camello.cuentas.dominio.ReglasDeSesion;

/** Acceso a la tabla sesion. */
@Repository
public class SesionRepositorio {

    private final JdbcTemplate jdbcTemplate;

    public SesionRepositorio(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Crea la sesión y devuelve su id, para poder firmar el token de renovación con él.
     * Almacena una huella vacía que se reemplaza tras emitir el token de renovación.
     */
    public long crear(long cuentaId, Instant creadaEn, Instant venceEn) {
        KeyHolder holder = new GeneratedKeyHolder();
        jdbcTemplate.update((PreparedStatementCreator) con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO sesion (cuenta_id, token_renovacion_hash, creada_en, vence_en)
                    VALUES (?, ?, ?, ?)""", new String[] {"id"});
            ps.setLong(1, cuentaId);
            ps.setString(2, "placeholder:" + UUID.randomUUID());
            ps.setObject(3, enBase(creadaEn));
            ps.setObject(4, enBase(venceEn));
            return ps;
        }, holder);
        return (Long) holder.getKeys().get("id");
    }

    public Optional<ReglasDeSesion.SesionGuardada> buscarPorId(long sesionId) {
        return buscar(sesionId, false);
    }

    public Optional<ReglasDeSesion.SesionGuardada> buscarParaActualizar(long sesionId) {
        return buscar(sesionId, true);
    }

    public void registrarRenovacion(long sesionId, String tokenRenovacionHash, Instant venceEn) {
        jdbcTemplate.update("""
                UPDATE sesion
                SET token_renovacion_hash = ?, vence_en = ?
                WHERE id = ? AND cerrada_en IS NULL
                """, tokenRenovacionHash, enBase(venceEn), sesionId);
    }

    public void cerrar(long sesionId, Instant ahora) {
        jdbcTemplate.update("""
                UPDATE sesion
                SET cerrada_en = ?
                WHERE id = ? AND cerrada_en IS NULL
                """, enBase(ahora), sesionId);
    }

    /** Anula el token de renovación sin cerrar el token de acceso, que vence por su cuenta. */
    public void revocarRenovacion(long sesionId, String marcador) {
        jdbcTemplate.update("""
                UPDATE sesion
                SET token_renovacion_hash = ?
                WHERE id = ? AND cerrada_en IS NULL
                """, marcador, sesionId);
    }

    private Optional<ReglasDeSesion.SesionGuardada> buscar(long sesionId, boolean bloquear) {
        String consulta = """
                SELECT id, cuenta_id, token_renovacion_hash, creada_en, vence_en, cerrada_en
                FROM sesion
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
