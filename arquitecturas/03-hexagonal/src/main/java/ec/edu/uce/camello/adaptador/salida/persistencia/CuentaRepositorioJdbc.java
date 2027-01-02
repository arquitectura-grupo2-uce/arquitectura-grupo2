package ec.edu.uce.camello.adaptador.salida.persistencia;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;

import ec.edu.uce.camello.cuentas.Cuenta;
import ec.edu.uce.camello.cuentas.CuentaRepositorio;
import ec.edu.uce.camello.cuentas.dominio.ReglasDeCuenta;
import ec.edu.uce.camello.dominio.cuentas.Rol;
import ec.edu.uce.camello.dominio.errores.CodigoDeError;
import ec.edu.uce.camello.dominio.errores.ErrorDeNegocio;

/** Acceso en PostgreSQL a las tablas cuenta, estudiante y negocio. */
@Repository
public class CuentaRepositorioJdbc implements CuentaRepositorio {

    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transacciones;

    public CuentaRepositorioJdbc(
            @Qualifier("jdbcCuentas") JdbcTemplate jdbcTemplate,
            @Qualifier("transaccionCuentas") TransactionTemplate transacciones) {
        this.jdbcTemplate = jdbcTemplate;
        this.transacciones = transacciones;
    }

    @Override
    public boolean existeCorreo(String correo) {
        Boolean existe = jdbcTemplate.queryForObject("""
                SELECT EXISTS (
                    SELECT 1 FROM cuenta WHERE lower(correo) = lower(?)
                )
                """, Boolean.class, correo);
        return Boolean.TRUE.equals(existe);
    }

    @Override
    public Optional<Cuenta> buscarPorCorreo(String correo) {
        return jdbcTemplate.query("""
                SELECT id, rol, nombre, correo, correo_verificado
                FROM cuenta
                WHERE lower(correo) = lower(?)
                """, this::mapearCuenta, correo).stream().findFirst();
    }

    @Override
    public Optional<Cuenta> buscarPorId(long cuentaId) {
        return jdbcTemplate.query("""
                SELECT id, rol, nombre, correo, correo_verificado
                FROM cuenta
                WHERE id = ?
                """, this::mapearCuenta, cuentaId).stream().findFirst();
    }

    @Override
    public Optional<String> buscarFotoUrl(long cuentaId) {
        return jdbcTemplate.queryForList("""
                SELECT foto_url
                FROM cuenta
                WHERE id = ?
                """, String.class, cuentaId).stream().findFirst();
    }

    @Override
    public Cuenta crear(ReglasDeCuenta.CuentaValidada datos, String fotoUrl) {
        try {
            return transacciones.execute(estado -> {
                Long id = jdbcTemplate.queryForObject("""
                        INSERT INTO cuenta (rol, nombre, correo, correo_verificado, foto_url)
                        VALUES (?, ?, ?, false, ?)
                        RETURNING id
                        """, Long.class,
                        datos.rol().name(), datos.nombre(), datos.correo(), fotoUrl);
                if (datos.rol() == Rol.ESTUDIANTE) {
                    jdbcTemplate.update("INSERT INTO estudiante (cuenta_id) VALUES (?)", id);
                } else {
                    jdbcTemplate.update("INSERT INTO negocio (cuenta_id) VALUES (?)", id);
                }
                return new Cuenta(id, datos.rol(), datos.nombre(), datos.correo(), false);
            });
        } catch (DuplicateKeyException error) {
            throw new ErrorDeNegocio(CodigoDeError.CUENTA_EXISTENTE, "Ese correo ya está registrado.");
        }
    }

    @Override
    public void marcarCorreoVerificado(long cuentaId) {
        jdbcTemplate.update("""
                UPDATE cuenta
                SET correo_verificado = true
                WHERE id = ? AND NOT correo_verificado
                """, cuentaId);
    }

    @Override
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
