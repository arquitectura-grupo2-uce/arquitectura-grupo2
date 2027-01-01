package ec.edu.uce.camello.configuracion;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.springframework.beans.factory.annotation.Qualifier;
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

/** Dos bases PostgreSQL separadas: cuentas+catalogos (primaria) y postulaciones. */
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
            @Qualifier("propiedadesCuentas") DataSourceProperties propiedades) {
        return propiedades.initializeDataSourceBuilder().type(HikariDataSource.class).build();
    }

    @Bean
    @Primary
    public JdbcTemplate cuentasJdbcTemplate(@Qualifier("cuentasDataSource") DataSource dataSource) {
        return new JdbcTemplate(dataSource);
    }

    @Bean
    @Primary
    public PlatformTransactionManager cuentasTransactionManager(
            @Qualifier("cuentasDataSource") DataSource dataSource) {
        return new DataSourceTransactionManager(dataSource);
    }

    @Bean(initMethod = "migrate")
    @Primary
    public Flyway flywayCuentas(@Qualifier("cuentasDataSource") DataSource dataSource) {
        return Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/cuentas")
                .schemas("public")
                .defaultSchema("public")
                .load();
    }

    @Bean
    @ConfigurationProperties("camello.datos.postulaciones")
    public DataSourceProperties propiedadesPostulaciones() {
        return new DataSourceProperties();
    }

    @Bean
    @ConfigurationProperties("camello.datos.postulaciones.hikari")
    public HikariDataSource postulacionesDataSource(
            @Qualifier("propiedadesPostulaciones") DataSourceProperties propiedades) {
        return propiedades.initializeDataSourceBuilder().type(HikariDataSource.class).build();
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

    @Bean(initMethod = "migrate")
    public Flyway flywayPostulaciones(
            @Qualifier("postulacionesDataSource") DataSource dataSource) {
        return Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/postulaciones")
                .schemas("public")
                .defaultSchema("public")
                .load();
    }
}
