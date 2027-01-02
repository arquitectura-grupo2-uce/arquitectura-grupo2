package ec.edu.uce.camello.cuentas;

import java.time.Instant;
import java.util.Optional;

import ec.edu.uce.camello.cuentas.dominio.ReglasDeSesion;

public interface SesionRepositorio {

    /** Reserva el id antes de crear la sesión para firmar el token de renovación con su id. */
    long reservarId();

    void crear(
            long id, long cuentaId, String tokenRenovacionHash, Instant creadaEn, Instant venceEn);

    Optional<ReglasDeSesion.SesionGuardada> buscarPorId(long sesionId);

    /** Verifica y rota (o cierra si hubo reutilización) de forma atómica. */
    Optional<ReglasDeSesion.ResultadoDeRenovacion> rotarSiValida(
            long sesionId,
            long cuentaId,
            String huellaPresentada,
            String nuevaHuella,
            Instant ahora,
            Instant nuevoVenceEn);

    /** Anula el token de renovación sin cerrar el token de acceso, que vence por su cuenta. */
    void revocarRenovacion(long sesionId, String marcador);
}
