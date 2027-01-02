package ec.edu.uce.camello.configuracion;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.zaxxer.hikari.HikariDataSource;

import ec.edu.uce.camello.adaptador.salida.persistencia.TransaccionSpring;
import ec.edu.uce.camello.aplicacion.comun.puerto.salida.Transaccion;

/**
 * Configura un acceso relacional y un esquema Flyway independiente por cada módulo
 * (prefijo + módulo, p. ej. hexagonal_cuentas o hexagonal_pruebas_cuentas),
 * de modo que cualquier módulo pueda moverse a otra base cambiando solo propiedades
 * y las pruebas nunca toquen los esquemas principales.
 */
@Configuration
public class ConfiguracionDeBasesRelacionales {

    @Bean
    @Primary
    @ConfigurationProperties("camello.datos.cuentas")
    public DataSourceProperties propiedadesCuentas() {
        return new DataSourceProperties();
    }

    @Bean
    @Primary
    @ConfigurationProperties("camello.datos.cuentas.hikari")
    public HikariDataSource cuentasDataSource(
            @Qualifier("propiedadesCuentas") DataSourceProperties propiedades,
            @Value("${camello.datos.prefijo-esquema}") String prefijoEsquema) {
        return crearDataSource(propiedades, prefijoEsquema, "cuentas");
    }

    @Bean({"cuentasJdbcTemplate", "jdbcCuentas"})
    @Primary
    public JdbcTemplate cuentasJdbcTemplate(@Qualifier("cuentasDataSource") DataSource dataSource) {
        return new JdbcTemplate(dataSource);
    }

    @Bean({"cuentasTransactionManager", "gestorCuentas"})
    @Primary
    public PlatformTransactionManager cuentasTransactionManager(
            @Qualifier("cuentasDataSource") DataSource dataSource) {
        return new DataSourceTransactionManager(dataSource);
    }

    @Bean("transaccionCuentas")
    public TransactionTemplate cuentasTransactionTemplate(
            @Qualifier("gestorCuentas") PlatformTransactionManager gestor) {
        return new TransactionTemplate(gestor);
    }

    @Bean("transaccionDeCuentas")
    public Transaccion transaccionDeCuentas(
            @Qualifier("transaccionCuentas") TransactionTemplate transacciones) {
        return new TransaccionSpring(transacciones);
    }

    @Bean(name = "flywayCuentas", initMethod = "migrate")
    @Primary
    public Flyway flywayCuentas(
            @Qualifier("cuentasDataSource") DataSource dataSource,
            @Value("${camello.datos.prefijo-esquema}") String prefijoEsquema) {
        return crearFlyway(dataSource, "cuentas", prefijoEsquema);
    }

    @Bean
    @ConfigurationProperties("camello.datos.ofertas")
    public DataSourceProperties propiedadesOfertas() {
        return new DataSourceProperties();
    }

    @Bean
    @ConfigurationProperties("camello.datos.ofertas.hikari")
    public HikariDataSource ofertasDataSource(
            @Qualifier("propiedadesOfertas") DataSourceProperties propiedades,
            @Value("${camello.datos.prefijo-esquema}") String prefijoEsquema) {
        return crearDataSource(propiedades, prefijoEsquema, "ofertas");
    }

    @Bean("jdbcOfertas")
    public JdbcTemplate ofertasJdbcTemplate(@Qualifier("ofertasDataSource") DataSource dataSource) {
        return new JdbcTemplate(dataSource);
    }

    @Bean("gestorOfertas")
    public PlatformTransactionManager ofertasTransactionManager(
            @Qualifier("ofertasDataSource") DataSource dataSource) {
        return new DataSourceTransactionManager(dataSource);
    }

    @Bean("transaccionOfertas")
    public TransactionTemplate ofertasTransactionTemplate(
            @Qualifier("gestorOfertas") PlatformTransactionManager gestor) {
        return new TransactionTemplate(gestor);
    }

    @Bean(name = "flywayOfertas", initMethod = "migrate")
    public Flyway flywayOfertas(
            @Qualifier("ofertasDataSource") DataSource dataSource,
            @Value("${camello.datos.prefijo-esquema}") String prefijoEsquema) {
        return crearFlyway(dataSource, "ofertas", prefijoEsquema);
    }

    @Bean
    @ConfigurationProperties("camello.datos.emparejamiento")
    public DataSourceProperties propiedadesEmparejamiento() {
        return new DataSourceProperties();
    }

    @Bean
    @ConfigurationProperties("camello.datos.emparejamiento.hikari")
    public HikariDataSource emparejamientoDataSource(
            @Qualifier("propiedadesEmparejamiento") DataSourceProperties propiedades,
            @Value("${camello.datos.prefijo-esquema}") String prefijoEsquema) {
        return crearDataSource(propiedades, prefijoEsquema, "emparejamiento");
    }

    @Bean("jdbcEmparejamiento")
    public JdbcTemplate emparejamientoJdbcTemplate(
            @Qualifier("emparejamientoDataSource") DataSource dataSource) {
        return new JdbcTemplate(dataSource);
    }

    @Bean("gestorEmparejamiento")
    public PlatformTransactionManager emparejamientoTransactionManager(
            @Qualifier("emparejamientoDataSource") DataSource dataSource) {
        return new DataSourceTransactionManager(dataSource);
    }

    @Bean("transaccionEmparejamiento")
    public TransactionTemplate emparejamientoTransactionTemplate(
            @Qualifier("gestorEmparejamiento") PlatformTransactionManager gestor) {
        return new TransactionTemplate(gestor);
    }

    @Bean(name = "flywayEmparejamiento", initMethod = "migrate")
    public Flyway flywayEmparejamiento(
            @Qualifier("emparejamientoDataSource") DataSource dataSource,
            @Value("${camello.datos.prefijo-esquema}") String prefijoEsquema) {
        return crearFlyway(dataSource, "emparejamiento", prefijoEsquema);
    }

    @Bean
    @ConfigurationProperties("camello.datos.postulaciones")
    public DataSourceProperties propiedadesPostulaciones() {
        return new DataSourceProperties();
    }

    @Bean
    @ConfigurationProperties("camello.datos.postulaciones.hikari")
    public HikariDataSource postulacionesDataSource(
            @Qualifier("propiedadesPostulaciones") DataSourceProperties propiedades,
            @Value("${camello.datos.prefijo-esquema}") String prefijoEsquema) {
        return crearDataSource(propiedades, prefijoEsquema, "postulaciones");
    }

    @Bean("jdbcPostulaciones")
    public JdbcTemplate postulacionesJdbcTemplate(
            @Qualifier("postulacionesDataSource") DataSource dataSource) {
        return new JdbcTemplate(dataSource);
    }

    @Bean("gestorPostulaciones")
    public PlatformTransactionManager postulacionesTransactionManager(
            @Qualifier("postulacionesDataSource") DataSource dataSource) {
        return new DataSourceTransactionManager(dataSource);
    }

    @Bean("transaccionPostulaciones")
    public TransactionTemplate postulacionesTransactionTemplate(
            @Qualifier("gestorPostulaciones") PlatformTransactionManager gestor) {
        return new TransactionTemplate(gestor);
    }

    @Bean("transaccionDePostulaciones")
    public Transaccion transaccionDePostulaciones(
            @Qualifier("transaccionPostulaciones") TransactionTemplate transacciones) {
        return new TransaccionSpring(transacciones);
    }

    @Bean(name = "flywayPostulaciones", initMethod = "migrate")
    public Flyway flywayPostulaciones(
            @Qualifier("postulacionesDataSource") DataSource dataSource,
            @Value("${camello.datos.prefijo-esquema}") String prefijoEsquema) {
        return crearFlyway(dataSource, "postulaciones", prefijoEsquema);
    }

    private static HikariDataSource crearDataSource(
            DataSourceProperties propiedades, String prefijoEsquema, String modulo) {
        HikariDataSource dataSource = propiedades.initializeDataSourceBuilder()
                .type(HikariDataSource.class)
                .build();
        dataSource.setSchema(esquema(prefijoEsquema, modulo));
        return dataSource;
    }

    private static Flyway crearFlyway(DataSource dataSource, String modulo, String prefijoEsquema) {
        String esquema = esquema(prefijoEsquema, modulo);
        return Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/" + modulo)
                .schemas(esquema)
                .defaultSchema(esquema)
                .createSchemas(true)
                .load();
    }

    private static String esquema(String prefijoEsquema, String modulo) {
        return prefijoEsquema + modulo;
    }
}
