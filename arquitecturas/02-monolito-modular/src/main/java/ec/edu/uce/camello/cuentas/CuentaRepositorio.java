package ec.edu.uce.camello.cuentas;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import ec.edu.uce.camello.cuentas.dominio.ReglasDeCuenta;
import ec.edu.uce.camello.cuentas.dominio.Rol;

/** Acceso a las tablas de cuentas: cuenta, estudiante y negocio. */
@Repository
class CuentaRepositorio {

    private final JdbcTemplate jdbcTemplate;

    public CuentaRepositorio(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public boolean existeCorreo(String correo) {
        Boolean existe = jdbcTemplate.queryForObject("""
                SELECT EXISTS (
                    SELECT 1 FROM cuentas.cuenta WHERE lower(correo) = lower(?)
                )
                """, Boolean.class, correo);
        return Boolean.TRUE.equals(existe);
    }

    public Optional<Cuenta> buscarPorCorreo(String correo) {
        return jdbcTemplate.query("""
                SELECT id, rol, nombre, correo, correo_verificado
                FROM cuentas.cuenta
                WHERE lower(correo) = lower(?)
                """, this::mapearCuenta, correo).stream().findFirst();
    }

    public Optional<Cuenta> buscarPorId(long cuentaId) {
        return jdbcTemplate.query("""
                SELECT id, rol, nombre, correo, correo_verificado
                FROM cuentas.cuenta
                WHERE id = ?
                """, this::mapearCuenta, cuentaId).stream().findFirst();
    }

    public Optional<String> buscarFotoUrl(long cuentaId) {
        return jdbcTemplate.queryForList("""
                SELECT foto_url
                FROM cuentas.cuenta
                WHERE id = ?
                """, String.class, cuentaId).stream().findFirst();
    }

    public Cuenta crear(ReglasDeCuenta.CuentaValidada datos, String fotoUrl) {
        Long id = jdbcTemplate.queryForObject("""
                INSERT INTO cuentas.cuenta (rol, nombre, correo, correo_verificado, foto_url)
                VALUES (?, ?, ?, false, ?)
                RETURNING id
                """, Long.class,
                datos.rol().name(), datos.nombre(), datos.correo(), fotoUrl);
        if (datos.rol() == Rol.ESTUDIANTE) {
            jdbcTemplate.update("INSERT INTO cuentas.estudiante (cuenta_id) VALUES (?)", id);
        } else {
            jdbcTemplate.update("INSERT INTO cuentas.negocio (cuenta_id) VALUES (?)", id);
        }
        return new Cuenta(id, datos.rol(), datos.nombre(), datos.correo(), false);
    }

    public void marcarCorreoVerificado(long cuentaId) {
        jdbcTemplate.update("""
                UPDATE cuentas.cuenta
                SET correo_verificado = true
                WHERE id = ? AND NOT correo_verificado
                """, cuentaId);
    }

    public boolean perfilCompleto(long cuentaId, Rol rol) {
        Boolean completo = rol == Rol.ESTUDIANTE
                ? jdbcTemplate.queryForObject("""
                        SELECT EXISTS (
                            SELECT 1 FROM cuentas.estudiante
                            WHERE cuenta_id = ? AND carrera IS NOT NULL
                        )
                        """, Boolean.class, cuentaId)
                : jdbcTemplate.queryForObject("""
                        SELECT EXISTS (
                            SELECT 1 FROM cuentas.negocio
                            WHERE cuenta_id = ? AND nombre IS NOT NULL
                        )
                        """, Boolean.class, cuentaId);
        return Boolean.TRUE.equals(completo);
    }

    private Cuenta mapearCuenta(ResultSet fila, int numero) throws SQLException {
        return new Cuenta(
                fila.getLong("id"),
                Rol.valueOf(fila.getString("rol")),
                fila.getString("nombre"),
                fila.getString("correo"),
                fila.getBoolean("correo_verificado"));
    }
}
