package ec.edu.uce.camello.clientes;

import java.util.Optional;

import ec.edu.uce.camello.cuentas.PerfilDelEstudiante;

/** Lo que Emparejamiento pide a Cuentas por HTTP. Nunca lee la base de Cuentas. */
public interface CuentasRemotas {

    /** Vacío si el estudiante no existe o todavía no completó su perfil. */
    Optional<PerfilDelEstudiante> buscarPerfil(long estudianteId);
}
