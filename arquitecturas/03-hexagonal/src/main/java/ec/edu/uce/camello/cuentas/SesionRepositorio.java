package ec.edu.uce.camello.cuentas;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Repository;

import ec.edu.uce.camello.cuentas.dominio.ReglasDeSesion;

/** Acceso en Redis a las sesiones: sesion:{id} y contador sesion:contador. */
@Repository
public class SesionRepositorio {

    private static final String PREFIJO = "sesion:";
    private static final String CONTADOR = "sesion:contador";

    private static final DefaultRedisScript<Long> SCRIPT_CREAR = new DefaultRedisScript<>("""
            redis.call('HSET', KEYS[1],
                'id', ARGV[1],
                'cuentaId', ARGV[2],
                'tokenRenovacionHash', ARGV[3],
                'creadaEn', ARGV[4],
                'venceEn', ARGV[5],
                'cerradaEn', '')
            redis.call('PEXPIRE', KEYS[1], ARGV[6])
            return 1
            """, Long.class);

    private static final DefaultRedisScript<String> SCRIPT_ROTAR = new DefaultRedisScript<>("""
            local key = KEYS[1]
            if redis.call('EXISTS', key) == 0 then
              return 'NO_EXISTE'
            end
            local cuentaId = redis.call('HGET', key, 'cuentaId')
            if cuentaId ~= ARGV[1] then
              return 'NO_EXISTE'
            end
            local cerradaEn = redis.call('HGET', key, 'cerradaEn')
            if cerradaEn and cerradaEn ~= '' then
              return 'CERRADA'
            end
            local actual = redis.call('HGET', key, 'tokenRenovacionHash')
            if not actual or string.sub(actual, 1, 9) == 'revocada:' then
              return 'REVOCADA'
            end
            local venceEn = tonumber(redis.call('HGET', key, 'venceEn'))
            local ahoraMs = tonumber(ARGV[4])
            if not venceEn or ahoraMs >= venceEn then
              return 'VENCIDA'
            end
            if actual == ARGV[2] then
              redis.call('HSET', key, 'tokenRenovacionHash', ARGV[3], 'venceEn', ARGV[5])
              redis.call('PEXPIRE', key, ARGV[6])
              return 'RENOVAR'
            end
            redis.call('HSET', key, 'cerradaEn', ARGV[4])
            return 'REUTILIZADA'
            """, String.class);

    private static final DefaultRedisScript<Long> SCRIPT_REVOCAR = new DefaultRedisScript<>("""
            local key = KEYS[1]
            if redis.call('EXISTS', key) == 0 then
              return 0
            end
            local cerradaEn = redis.call('HGET', key, 'cerradaEn')
            if not cerradaEn or cerradaEn == '' then
              redis.call('HSET', key, 'tokenRenovacionHash', ARGV[1])
            end
            return 1
            """, Long.class);

    private final StringRedisTemplate redis;

    public SesionRepositorio(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /** Reserva el id antes de crear la sesión para firmar el token de renovación con su id. */
    public long reservarId() {
        Long id = redis.opsForValue().increment(CONTADOR);
        if (id == null) {
            throw new IllegalStateException("No se pudo reservar el id de la sesión.");
        }
        return id;
    }

    public void crear(
            long id, long cuentaId, String tokenRenovacionHash, Instant creadaEn, Instant venceEn) {
        long ttlMs = Math.max(1L, Duration.between(creadaEn, venceEn).toMillis());
        redis.execute(
                SCRIPT_CREAR,
                List.of(clave(id)),
                String.valueOf(id),
                String.valueOf(cuentaId),
                tokenRenovacionHash,
                String.valueOf(creadaEn.toEpochMilli()),
                String.valueOf(venceEn.toEpochMilli()),
                String.valueOf(ttlMs));
    }

    public Optional<ReglasDeSesion.SesionGuardada> buscarPorId(long sesionId) {
        Map<Object, Object> campos = redis.opsForHash().entries(clave(sesionId));
        if (campos.isEmpty()) {
            return Optional.empty();
        }
        String cerradaTexto = texto(campos.get("cerradaEn"));
        Instant cerradaEn = cerradaTexto == null || cerradaTexto.isEmpty()
                ? null
                : Instant.ofEpochMilli(Long.parseLong(cerradaTexto));
        return Optional.of(new ReglasDeSesion.SesionGuardada(
                Long.parseLong(texto(campos.get("id"))),
                Long.parseLong(texto(campos.get("cuentaId"))),
                texto(campos.get("tokenRenovacionHash")),
                Instant.ofEpochMilli(Long.parseLong(texto(campos.get("creadaEn")))),
                Instant.ofEpochMilli(Long.parseLong(texto(campos.get("venceEn")))),
                cerradaEn));
    }

    /** Verifica y rota (o cierra si hubo reutilización) de forma atómica en Redis. */
    public Optional<ReglasDeSesion.ResultadoDeRenovacion> rotarSiValida(
            long sesionId,
            long cuentaId,
            String huellaPresentada,
            String nuevaHuella,
            Instant ahora,
            Instant nuevoVenceEn) {
        long ttlMs = Math.max(1L, Duration.between(ahora, nuevoVenceEn).toMillis());
        String resultado = redis.execute(
                SCRIPT_ROTAR,
                List.of(clave(sesionId)),
                String.valueOf(cuentaId),
                huellaPresentada,
                nuevaHuella,
                String.valueOf(ahora.toEpochMilli()),
                String.valueOf(nuevoVenceEn.toEpochMilli()),
                String.valueOf(ttlMs));
        if (resultado == null || "NO_EXISTE".equals(resultado)) {
            return Optional.empty();
        }
        return Optional.of(ReglasDeSesion.ResultadoDeRenovacion.valueOf(resultado));
    }

    /** Anula el token de renovación sin cerrar el token de acceso, que vence por su cuenta. */
    public void revocarRenovacion(long sesionId, String marcador) {
        redis.execute(SCRIPT_REVOCAR, List.of(clave(sesionId)), marcador);
    }

    private static String clave(long sesionId) {
        return PREFIJO + sesionId;
    }

    private static String texto(Object valor) {
        return valor == null ? null : valor.toString();
    }
}
