package ec.edu.uce.camello.adaptador.salida.persistencia;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;

import ec.edu.uce.camello.cuentas.CodigoRepositorio;
import ec.edu.uce.camello.cuentas.dominio.ReglasDeCodigo;

/** Acceso en PostgreSQL a la tabla codigo_ingreso con bloqueo por fila al consumir. */
@Repository
public class CodigoRepositorioJdbc implements CodigoRepositorio {

    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transacciones;

    public CodigoRepositorioJdbc(
            @Qualifier("jdbcCuentas") JdbcTemplate jdbcTemplate,
            @Qualifier("transaccionCuentas") TransactionTemplate transacciones) {
        this.jdbcTemplate = jdbcTemplate;
        this.transacciones = transacciones;
    }

    @Override
    public void invalidarVigentes(long cuentaId, Instant ahora) {
        jdbcTemplate.update("""
                UPDATE codigo_ingreso
                SET usado_en = ?
                WHERE cuenta_id = ? AND usado_en IS NULL
                """, enBase(ahora), cuentaId);
    }

    @Override
    public void insertar(long cuentaId, String codigoHash, Instant creadoEn, Instant venceEn) {
        jdbcTemplate.update("""
                INSERT INTO codigo_ingreso (cuenta_id, codigo_hash, creado_en, vence_en)
                VALUES (?, ?, ?, ?)
                """, cuentaId, codigoHash, enBase(creadoEn), enBase(venceEn));
    }

    @Override
    public Optional<ReglasDeCodigo.EstadoDeCodigo> consumirSiSirve(
            long cuentaId, String huellaPresentada, Instant ahora) {
        return transacciones.execute(estado -> {
            Optional<ReglasDeCodigo.CodigoGuardado> ultimo = jdbcTemplate.query("""
                    SELECT id, cuenta_id, codigo_hash, creado_en, vence_en, intentos_fallidos, usado_en
                    FROM codigo_ingreso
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
            if (ultimo.isEmpty()) {
                return Optional.empty();
            }
            ReglasDeCodigo.CodigoGuardado codigo = ultimo.get();
            ReglasDeCodigo.EstadoDeCodigo resultado = ReglasDeCodigo.evaluar(codigo, huellaPresentada, ahora);
            if (resultado == ReglasDeCodigo.EstadoDeCodigo.SIRVE) {
                jdbcTemplate.update("""
                        UPDATE codigo_ingreso
                        SET usado_en = ?
                        WHERE id = ? AND usado_en IS NULL
                        """, enBase(ahora), codigo.id());
            } else if (resultado == ReglasDeCodigo.EstadoDeCodigo.INCORRECTO) {
                jdbcTemplate.update("""
                        UPDATE codigo_ingreso
                        SET intentos_fallidos = intentos_fallidos + 1
                        WHERE id = ? AND intentos_fallidos < ?
                        """, codigo.id(), ReglasDeCodigo.MAX_INTENTOS_FALLIDOS);
            }
            return Optional.of(resultado);
        });
    }

    private static OffsetDateTime enBase(Instant instante) {
        return OffsetDateTime.ofInstant(instante, ZoneOffset.UTC);
    }

    private static Instant instante(OffsetDateTime valor) {
        return valor == null ? null : valor.toInstant();
    }
}
