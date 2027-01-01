package ec.edu.uce.camello.cuentas;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementCreator;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import ec.edu.uce.camello.cuentas.dominio.ReglasDeCuenta;
import ec.edu.uce.camello.cuentas.dominio.Rol;

/** Acceso a las tablas de cuentas: cuenta, estudiante y negocio. */
@Repository
public class CuentaRepositorio {

    private final JdbcTemplate jdbcTemplate;

    public CuentaRepositorio(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public boolean existeCorreo(String correo) {
        Boolean existe = jdbcTemplate.queryForObject("""
                SELECT EXISTS (
                    SELECT 1 FROM cuenta WHERE lower(correo) = lower(?)
                )
                """, Boolean.class, correo);
        return Boolean.TRUE.equals(existe);
    }

    public Optional<Cuenta> buscarPorCorreo(String correo) {
        return jdbcTemplate.query("""
                SELECT id, rol, nombre, correo, correo_verificado
                FROM cuenta
                WHERE lower(correo) = lower(?)
                """, this::mapearCuenta, correo).stream().findFirst();
    }

    public Optional<Cuenta> buscarPorId(long cuentaId) {
        return jdbcTemplate.query("""
                SELECT id, rol, nombre, correo, correo_verificado
                FROM cuenta
                WHERE id = ?
                """, this::mapearCuenta, cuentaId).stream().findFirst();
    }

    public Optional<String> buscarFotoUrl(long cuentaId) {
        return jdbcTemplate.queryForList("""
                SELECT foto_url
                FROM cuenta
                WHERE id = ?
                """, String.class, cuentaId).stream().findFirst();
    }

    public Cuenta crear(ReglasDeCuenta.CuentaValidada datos, String fotoUrl) {
        KeyHolder holder = new GeneratedKeyHolder();
        jdbcTemplate.update((PreparedStatementCreator) con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO cuenta (rol, nombre, correo, correo_verificado, foto_url)
                    VALUES (?, ?, ?, false, ?)""", new String[] {"id"});
            ps.setString(1, datos.rol().name());
            ps.setString(2, datos.nombre());
            ps.setString(3, datos.correo());
            ps.setString(4, fotoUrl);
            return ps;
        }, holder);
        Long id = (Long) holder.getKeys().get("id");
        if (datos.rol() == Rol.ESTUDIANTE) {
            jdbcTemplate.update("INSERT INTO estudiante (cuenta_id) VALUES (?)", id);
        } else {
            jdbcTemplate.update("INSERT INTO negocio (cuenta_id) VALUES (?)", id);
        }
        return new Cuenta(id, datos.rol(), datos.nombre(), datos.correo(), false);
    }

    public void marcarCorreoVerificado(long cuentaId) {
        jdbcTemplate.update("""
                UPDATE cuenta
                SET correo_verificado = true
                WHERE id = ? AND NOT correo_verificado
                """, cuentaId);
    }

    public boolean perfilCompleto(long cuentaId, Rol rol) {
        Boolean completo = rol == Rol.ESTUDIANTE
                ? jdbcTemplate.queryForObject("""
                        SELECT EXISTS (
                            SELECT 1 FROM estudiante
                            WHERE cuenta_id = ? AND carrera IS NOT NULL
                        )
                        """, Boolean.class, cuentaId)
                : jdbcTemplate.queryForObject("""
                        SELECT EXISTS (
                            SELECT 1 FROM negocio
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
