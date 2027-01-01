package ec.edu.uce.camello.cuentas;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Repository;

import ec.edu.uce.camello.cuentas.dominio.ReglasDeCodigo;

/** Acceso en Redis a los códigos de ingreso: clave codigo:{cuentaId}. */
@Repository
public class CodigoRepositorio {

    private static final String PREFIJO = "codigo:";

    private static final DefaultRedisScript<Long> SCRIPT_INSERTAR = new DefaultRedisScript<>("""
            redis.call('DEL', KEYS[1])
            redis.call('HSET', KEYS[1],
                'cuentaId', ARGV[1],
                'codigoHash', ARGV[2],
                'creadoEn', ARGV[3],
                'venceEn', ARGV[4],
                'intentosFallidos', '0',
                'usadoEn', '')
            redis.call('PEXPIRE', KEYS[1], ARGV[5])
            return 1
            """, Long.class);

    private static final DefaultRedisScript<Long> SCRIPT_INVALIDAR = new DefaultRedisScript<>("""
            if redis.call('EXISTS', KEYS[1]) == 0 then
              return 0
            end
            local usadoEn = redis.call('HGET', KEYS[1], 'usadoEn')
            if not usadoEn or usadoEn == '' then
              redis.call('HSET', KEYS[1], 'usadoEn', ARGV[1])
            end
            return 1
            """, Long.class);

    private static final DefaultRedisScript<String> SCRIPT_CONSUMIR = new DefaultRedisScript<>("""
            local key = KEYS[1]
            if redis.call('EXISTS', key) == 0 then
              return 'NO_EXISTE'
            end
            local usadoEn = redis.call('HGET', key, 'usadoEn')
            if usadoEn and usadoEn ~= '' then
              return 'USADO'
            end
            local venceEn = tonumber(redis.call('HGET', key, 'venceEn'))
            local ahoraMs = tonumber(ARGV[2])
            if not venceEn or ahoraMs >= venceEn then
              return 'VENCIDO'
            end
            local intentos = tonumber(redis.call('HGET', key, 'intentosFallidos') or '0')
            local maxIntentos = tonumber(ARGV[3])
            if intentos >= maxIntentos then
              return 'ANULADO'
            end
            local hash = redis.call('HGET', key, 'codigoHash')
            if hash == ARGV[1] then
              redis.call('HSET', key, 'usadoEn', ARGV[2])
              return 'SIRVE'
            end
            redis.call('HINCRBY', key, 'intentosFallidos', 1)
            return 'INCORRECTO'
            """, String.class);

    private final StringRedisTemplate redis;

    public CodigoRepositorio(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /** Un código nuevo anula el anterior que todavía no se usó. */
    public void invalidarVigentes(long cuentaId, Instant ahora) {
        redis.execute(SCRIPT_INVALIDAR, List.of(clave(cuentaId)), String.valueOf(ahora.toEpochMilli()));
    }

    public void insertar(long cuentaId, String codigoHash, Instant creadoEn, Instant venceEn) {
        long ttlMs = Math.max(1L, Duration.between(creadoEn, venceEn).toMillis());
        redis.execute(
                SCRIPT_INSERTAR,
                List.of(clave(cuentaId)),
                String.valueOf(cuentaId),
                codigoHash,
                String.valueOf(creadoEn.toEpochMilli()),
                String.valueOf(venceEn.toEpochMilli()),
                String.valueOf(ttlMs));
    }

    /** Evalúa y consume o incrementa intentos en una sola operación atómica en Redis. */
    public Optional<ReglasDeCodigo.EstadoDeCodigo> consumirSiSirve(
            long cuentaId, String huellaPresentada, Instant ahora) {
        String resultado = redis.execute(
                SCRIPT_CONSUMIR,
                List.of(clave(cuentaId)),
                huellaPresentada,
                String.valueOf(ahora.toEpochMilli()),
                String.valueOf(ReglasDeCodigo.MAX_INTENTOS_FALLIDOS));
        if (resultado == null || "NO_EXISTE".equals(resultado)) {
            return Optional.empty();
        }
        return Optional.of(ReglasDeCodigo.EstadoDeCodigo.valueOf(resultado));
    }

    private static String clave(long cuentaId) {
        return PREFIJO + cuentaId;
    }
}
