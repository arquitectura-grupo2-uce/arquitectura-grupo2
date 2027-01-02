package ec.edu.uce.camello.cuentas;

import java.time.Instant;
import java.util.Optional;

import ec.edu.uce.camello.cuentas.dominio.ReglasDeCodigo;

public interface CodigoRepositorio {

    /** Un código nuevo anula el anterior que todavía no se usó. */
    void invalidarVigentes(long cuentaId, Instant ahora);

    void insertar(long cuentaId, String codigoHash, Instant creadoEn, Instant venceEn);

    /** Evalúa y consume o incrementa intentos en una sola operación atómica. */
    Optional<ReglasDeCodigo.EstadoDeCodigo> consumirSiSirve(
            long cuentaId, String huellaPresentada, Instant ahora);
}
