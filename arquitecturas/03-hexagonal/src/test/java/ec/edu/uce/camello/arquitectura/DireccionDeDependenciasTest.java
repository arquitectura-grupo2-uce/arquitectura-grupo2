package ec.edu.uce.camello.arquitectura;

import org.junit.jupiter.api.Test;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Verifica que las dependencias de la hexagonal apunten hacia adentro:
 * el dominio no depende de nadie, la aplicacion solo depende del dominio y de si misma,
 * y ninguno de los dos conoce adaptadores ni infraestructura.
 */
class DireccionDeDependenciasTest {

    private static final String DOMINIO = "..camello.dominio..";
    private static final String APLICACION = "..camello.aplicacion..";

    private static final JavaClasses CLASES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("ec.edu.uce.camello");

    @Test
    void elDominioSoloDependeDeSiMismoYDeJava() {
        classes()
                .that().resideInAPackage(DOMINIO)
                .should().onlyDependOnClassesThat().resideInAnyPackage(
                        "java..",
                        DOMINIO
                )
                .because("el dominio es el centro y no puede depender de frameworks, base de datos ni adaptadores")
                .check(CLASES);
    }

    @Test
    void elDominioNoUsaAdaptadoresNiInfraestructura() {
        noClasses()
                .that().resideInAPackage(DOMINIO)
                .should().dependOnClassesThat().resideInAnyPackage(
                        "..camello.adaptador..",
                        "..camello.configuracion..",
                        "org.springframework..",
                        "jakarta..",
                        "javax..",
                        "java.sql..",
                        "com.fasterxml.jackson.."
                )
                .because("si el dominio usa un adaptador o una libreria de infraestructura, la prueba debe fallar")
                .check(CLASES);
    }

    @Test
    void laAplicacionSoloDependeDeJavaDelDominioYDeSiMisma() {
        classes()
                .that().resideInAPackage(APLICACION)
                .should().onlyDependOnClassesThat().resideInAnyPackage(
                        "java..",
                        DOMINIO,
                        APLICACION
                )
                .because("los casos de uso solo pueden usar el dominio y sus propios puertos")
                .check(CLASES);
    }

    @Test
    void laAplicacionNoDependeDeAdaptadoresNiConfiguracion() {
        noClasses()
                .that().resideInAPackage(APLICACION)
                .should().dependOnClassesThat().resideInAnyPackage(
                        "..camello.adaptador..",
                        "..camello.configuracion.."
                )
                .because("los adaptadores y la configuracion dependen de la aplicacion, nunca al reves")
                .check(CLASES);
    }

    @Test
    void losAdaptadoresDeEntradaYSalidaNoSeConocenEntreSi() {
        noClasses()
                .that().resideInAPackage("..camello.adaptador.entrada..")
                .should().dependOnClassesThat().resideInAPackage("..camello.adaptador.salida..")
                .because("un adaptador de entrada llama a puertos de entrada, no a la persistencia")
                .check(CLASES);
        noClasses()
                .that().resideInAPackage("..camello.adaptador.salida..")
                .should().dependOnClassesThat().resideInAPackage("..camello.adaptador.entrada..")
                .because("un adaptador de salida implementa puertos de salida y no conoce a los de entrada")
                .check(CLASES);
    }

    @Test
    void soloPersistenciaYConfiguracionConocenJdbcSqlOMotoresDeBase() {
        noClasses()
                .that().resideOutsideOfPackages(
                        "..camello.adaptador.salida.persistencia..",
                        "..camello.configuracion..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "org.springframework.jdbc..",
                        "org.springframework.dao..",
                        "java.sql..",
                        "javax.sql..",
                        "org.flywaydb..",
                        "com.mongodb..",
                        "org.bson..",
                        "org.springframework.data..")
                .because("solo la capa de persistencia y configuracion conocen JDBC, SQL y motores de base")
                .check(CLASES);
    }

    @Test
    void catalogosCuentasYOfertasNoDependenDeAdaptadoresDePersistencia() {
        noClasses()
                .that().resideInAnyPackage(
                        "..camello.catalogos..",
                        "..camello.cuentas..",
                        "..camello.ofertas..")
                .should().dependOnClassesThat().resideInAPackage("..camello.adaptador.salida.persistencia..")
                .because("los modulos dependen de interfaces de repositorio, nunca del adaptador JDBC")
                .check(CLASES);
    }
}
