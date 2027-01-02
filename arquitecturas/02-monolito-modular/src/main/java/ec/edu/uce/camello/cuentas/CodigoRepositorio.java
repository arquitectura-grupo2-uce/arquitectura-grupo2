package ec.edu.uce.camello.cuentas;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import ec.edu.uce.camello.cuentas.dominio.ReglasDeCodigo;

/** Acceso a la tabla codigo_ingreso. */
@Repository
class CodigoRepositorio {

    private final JdbcTemplate jdbcTemplate;

    public CodigoRepositorio(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** Un código nuevo anula los anteriores que todavía no se usaron. */
    public void invalidarVigentes(long cuentaId, Instant ahora) {
        jdbcTemplate.update("""
                UPDATE cuentas.codigo_ingreso
                SET usado_en = ?
                WHERE cuenta_id = ? AND usado_en IS NULL
                """, enBase(ahora), cuentaId);
    }

    public void insertar(long cuentaId, String codigoHash, Instant creadoEn, Instant venceEn) {
        jdbcTemplate.update("""
                INSERT INTO cuentas.codigo_ingreso (cuenta_id, codigo_hash, creado_en, vence_en)
                VALUES (?, ?, ?, ?)
                """, cuentaId, codigoHash, enBase(creadoEn), enBase(venceEn));
    }

    public Optional<ReglasDeCodigo.CodigoGuardado> buscarUltimoParaActualizar(long cuentaId) {
        return jdbcTemplate.query("""
                SELECT id, cuenta_id, codigo_hash, creado_en, vence_en, intentos_fallidos, usado_en
                FROM cuentas.codigo_ingreso
                WHERE cuenta_id = ?
                ORDER BY creado_en DESC, id DESC
                LIMIT 1
                FOR UPDATE
                """, (fila, numero) -> new ReglasDeCodigo.CodigoGuardado(
                fila.getLong("id"),
                fila.getLong("cuenta_id"),
                fila.getString("codigo_hash"),
                fila.getObject("creado_en", OffsetDateTime.class).toInstant(),
                fila.getObject("vence_en", OffsetDateTime.class).toInstant(),
                fila.getInt("intentos_fallidos"),
                instante(fila.getObject("usado_en", OffsetDateTime.class))), cuentaId)
                .stream().findFirst();
    }

    public void registrarIntentoFallido(long codigoId) {
        jdbcTemplate.update("""
                UPDATE cuentas.codigo_ingreso
                SET intentos_fallidos = intentos_fallidos + 1
                WHERE id = ? AND intentos_fallidos < ?
                """, codigoId, ReglasDeCodigo.MAX_INTENTOS_FALLIDOS);
    }

    public void marcarUsado(long codigoId, Instant ahora) {
        jdbcTemplate.update("""
                UPDATE cuentas.codigo_ingreso
                SET usado_en = ?
                WHERE id = ? AND usado_en IS NULL
                """, enBase(ahora), codigoId);
    }

    private static OffsetDateTime enBase(Instant instante) {
        return OffsetDateTime.ofInstant(instante, ZoneOffset.UTC);
    }

    private static Instant instante(OffsetDateTime valor) {
        return valor == null ? null : valor.toInstant();
    }
}
