package ec.edu.uce.camello.cuentas;

import java.util.Map;
import java.util.Optional;

import ec.edu.uce.camello.cuentas.dominio.Rol;

/** Interfaz pública del módulo Cuentas: lo que presta para que nadie más lea sus tablas. */
public interface CuentasApi {

    /** Está vacío si el estudiante todavía no completa su perfil. */
    Optional<PerfilDelEstudiante> buscarPerfil(long estudianteId);

    /** No incluye el sector, porque ese dato solo lo ve el dueño de la cuenta. */
    DatosDelPostulante buscarPostulante(long estudianteId);

    /** Solo se muestra a quien ya aceptaron, así que se pide aparte de los datos del local. */
    String buscarDireccion(long negocioId);

    Rol buscarRol(long cuentaId);

    /** Vacío si la cuenta no es un negocio con el perfil completo. */
    Optional<DatosDelLocal> buscarLocal(long negocioId);

    Map<Long, DatosDelLocal> consultarLocales();

    /** Guarda la foto y devuelve su dirección. */
    String guardarFoto(byte[] contenido, String extension);

    void eliminarFoto(String fotoUrl);
}
