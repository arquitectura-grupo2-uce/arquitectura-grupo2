package ec.edu.uce.camello.cuentas;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import ec.edu.uce.camello.cuentas.dominio.EstadoDeRevision;
import ec.edu.uce.camello.cuentas.dominio.ReglasDePerfilNegocio;

/** Acceso a las tablas del perfil del negocio: negocio, negocio_rasgo y la cuenta dueña. */
@Repository
class NegocioRepositorio {

    private static final ZoneId HORA_OFICIAL = ZoneId.of("America/Guayaquil");

    private final JdbcTemplate jdbcTemplate;

    public NegocioRepositorio(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public record PerfilGuardado(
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

    /** Vacío cuando la cuenta no existe, no es de negocio o todavía no completó su perfil. */
    public Optional<PerfilGuardado> buscarPerfil(long negocioId) {
        return jdbcTemplate.query("""
                SELECT c.nombre AS responsable, c.correo_verificado, c.foto_url, c.creada_en,
                       n.nombre, n.tipo, n.barrio, n.direccion,
                       n.revision_identidad, n.revision_direccion
                FROM cuentas.negocio n
                JOIN cuentas.cuenta c ON c.id = n.cuenta_id
                WHERE n.cuenta_id = ? AND n.nombre IS NOT NULL AND c.rol = 'EMPLEADOR'
                """, (fila, numero) -> new PerfilGuardado(
                fila.getString("nombre"),
                fila.getString("tipo"),
                fila.getString("barrio"),
                fila.getString("direccion"),
                EstadoDeRevision.valueOf(fila.getString("revision_identidad")),
                EstadoDeRevision.valueOf(fila.getString("revision_direccion")),
                fila.getString("responsable"),
                fila.getBoolean("correo_verificado"),
                fila.getString("foto_url"),
                fila.getObject("creada_en", OffsetDateTime.class)
                        .atZoneSameInstant(HORA_OFICIAL).toLocalDate(),
                rasgosDe(negocioId, "BUSCA_AYUDA"),
                rasgosDe(negocioId, "ESTILO"),
                rasgosDe(negocioId, "PROMESA")), negocioId).stream().findFirst();
    }

    /** Reemplaza los datos y todos los rasgos del negocio; el servicio lo llama en una transacción. */
    public void guardarPerfil(
            long negocioId,
            ReglasDePerfilNegocio.PerfilValidado perfil,
            EstadoDeRevision revisionIdentidad,
            EstadoDeRevision revisionDireccion) {
        jdbcTemplate.update("""
                UPDATE cuentas.negocio
                SET nombre = ?, tipo = ?, barrio = ?, direccion = ?,
                    revision_identidad = ?, revision_direccion = ?
                WHERE cuenta_id = ?
                """, perfil.nombreNegocio(), perfil.tipo(), perfil.barrio(), perfil.direccion(),
                revisionIdentidad.name(), revisionDireccion.name(), negocioId);

        jdbcTemplate.update("DELETE FROM cuentas.negocio_rasgo WHERE negocio_id = ?", negocioId);
        insertarRasgos(negocioId, "ESTILO", perfil.estilos());
        insertarRasgos(negocioId, "PROMESA", perfil.promesas());
        insertarRasgos(negocioId, "BUSCA_AYUDA", perfil.buscaAyudaEn());
    }

    private List<String> rasgosDe(long negocioId, String tipo) {
        return jdbcTemplate.queryForList("""
                SELECT valor
                FROM cuentas.negocio_rasgo
                WHERE negocio_id = ? AND tipo = ?
                ORDER BY valor
                """, String.class, negocioId, tipo);
    }

    private void insertarRasgos(long negocioId, String tipo, List<String> valores) {
        for (String valor : valores) {
            jdbcTemplate.update("""
                    INSERT INTO cuentas.negocio_rasgo (negocio_id, tipo, valor)
                    VALUES (?, ?, ?)
                    """, negocioId, tipo, valor);
        }
    }
}
