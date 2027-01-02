package ec.edu.uce.camello.cuentas;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import ec.edu.uce.camello.cuentas.dominio.EstadoDeRevision;
import ec.edu.uce.camello.cuentas.dominio.ReglasDePerfilNegocio;

public interface NegocioRepositorio {

    record PerfilGuardado(
            String nombreNegocio,
            String tipo,
            String barrio,
            String direccion,
            EstadoDeRevision revisionIdentidad,
            EstadoDeRevision revisionDireccion,
            String responsable,
            boolean correoVerificado,
            String fotoUrl,
            LocalDate desde,
            List<String> buscaAyudaEn,
            List<String> estilos,
            List<String> promesas) {
    }

    Optional<PerfilGuardado> buscarPerfil(long negocioId);

    void guardarPerfil(
            long negocioId,
            ReglasDePerfilNegocio.PerfilValidado perfil,
            EstadoDeRevision revisionIdentidad,
            EstadoDeRevision revisionDireccion);
}
