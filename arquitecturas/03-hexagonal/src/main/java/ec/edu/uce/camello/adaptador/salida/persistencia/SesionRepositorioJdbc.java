package ec.edu.uce.camello.adaptador.salida.persistencia;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;

import ec.edu.uce.camello.cuentas.SesionRepositorio;
import ec.edu.uce.camello.cuentas.dominio.ReglasDeSesion;

/** Acceso en PostgreSQL a la tabla sesion con bloqueo por fila al rotar el token. */
@Repository
public class SesionRepositorioJdbc implements SesionRepositorio {

    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transacciones;

    public SesionRepositorioJdbc(
            @Qualifier("jdbcCuentas") JdbcTemplate jdbcTemplate,
            @Qualifier("transaccionCuentas") TransactionTemplate transacciones) {
        this.jdbcTemplate = jdbcTemplate;
        this.transacciones = transacciones;
    }

    @Override
    public long reservarId() {
        Long id = jdbcTemplate.queryForObject(
                "SELECT nextval(pg_get_serial_sequence('sesion', 'id'))", Long.class);
        if (id == null) {
            throw new IllegalStateException("No se pudo reservar el id de la sesión.");
        }
        return id;
    }

    @Override
    public void crear(
            long id, long cuentaId, String tokenRenovacionHash, Instant creadaEn, Instant venceEn) {
        jdbcTemplate.update("""
                INSERT INTO sesion (id, cuenta_id, token_renovacion_hash, creada_en, vence_en)
                VALUES (?, ?, ?, ?, ?)
                """, id, cuentaId, tokenRenovacionHash, enBase(creadaEn), enBase(venceEn));
    }

    @Override
    public Optional<ReglasDeSesion.SesionGuardada> buscarPorId(long sesionId) {
        return buscar(sesionId, false);
    }

    @Override
    public Optional<ReglasDeSesion.ResultadoDeRenovacion> rotarSiValida(
            long sesionId,
            long cuentaId,
            String huellaPresentada,
            String nuevaHuella,
            Instant ahora,
            Instant nuevoVenceEn) {
        return transacciones.execute(estado -> {
            Optional<ReglasDeSesion.SesionGuardada> encontrada = buscar(sesionId, true);
            if (encontrada.isEmpty() || encontrada.get().cuentaId() != cuentaId) {
                return Optional.empty();
            }
            ReglasDeSesion.ResultadoDeRenovacion resultado = ReglasDeSesion.evaluarRenovacion(
                    encontrada.get(), huellaPresentada, ahora);
            if (resultado == ReglasDeSesion.ResultadoDeRenovacion.RENOVAR) {
                jdbcTemplate.update("""
                        UPDATE sesion
                        SET token_renovacion_hash = ?, vence_en = ?
                        WHERE id = ? AND cerrada_en IS NULL
                        """, nuevaHuella, enBase(nuevoVenceEn), sesionId);
            } else if (resultado == ReglasDeSesion.ResultadoDeRenovacion.REUTILIZADA) {
                jdbcTemplate.update("""
                        UPDATE sesion
                        SET cerrada_en = ?
                        WHERE id = ? AND cerrada_en IS NULL
                        """, enBase(ahora), sesionId);
            }
            return Optional.of(resultado);
        });
    }

    @Override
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
