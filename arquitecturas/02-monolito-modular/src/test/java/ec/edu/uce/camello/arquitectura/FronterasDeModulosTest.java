package ec.edu.uce.camello.arquitectura;

import java.util.Set;

import org.junit.jupiter.api.Test;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/** Verifica que cada módulo solo exponga su interfaz pública y no existan ciclos. */
class FronterasDeModulosTest {

    private static final String PAQUETE_BASE = "ec.edu.uce.camello";

    private static final JavaClasses CLASES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(PAQUETE_BASE);

    private static final Set<String> PUBLICOS_CUENTAS = Set.of(
            PAQUETE_BASE + ".cuentas.CuentasApi",
            PAQUETE_BASE + ".cuentas.PerfilDelEstudiante",
            PAQUETE_BASE + ".cuentas.ClaseDelEstudiante",
            PAQUETE_BASE + ".cuentas.DatosDelPostulante",
            PAQUETE_BASE + ".cuentas.DatosDelLocal",
            PAQUETE_BASE + ".cuentas.ArchivoDeFoto",
            PAQUETE_BASE + ".cuentas.HistorialDelNegocio",
            PAQUETE_BASE + ".cuentas.NotasDeEstudiantes",
            PAQUETE_BASE + ".cuentas.Nota",
            PAQUETE_BASE + ".cuentas.NotaDelNegocio",
            PAQUETE_BASE + ".cuentas.dominio.Rol",
            PAQUETE_BASE + ".cuentas.seguridad.Publico",
            PAQUETE_BASE + ".cuentas.seguridad.RequiereRol",
            PAQUETE_BASE + ".cuentas.seguridad.SesionAutenticada"
    );

    private static final Set<String> PUBLICOS_OFERTAS = Set.of(
            PAQUETE_BASE + ".ofertas.OfertasApi",
            PAQUETE_BASE + ".ofertas.Oferta",
            PAQUETE_BASE + ".ofertas.Turno"
    );

    private static final Set<String> PUBLICOS_EMPAREJAMIENTO = Set.of(
            PAQUETE_BASE + ".emparejamiento.EmparejamientoApi",
            PAQUETE_BASE + ".emparejamiento.Recomendacion",
            PAQUETE_BASE + ".emparejamiento.Afinidad",
            PAQUETE_BASE + ".emparejamiento.Choque"
    );

    private static final Set<String> PUBLICOS_POSTULACIONES = Set.of(
            PAQUETE_BASE + ".postulaciones.PostulacionesApi",
            PAQUETE_BASE + ".postulaciones.PostulacionEnviada",
            PAQUETE_BASE + ".postulaciones.PostulacionRecibida",
            PAQUETE_BASE + ".postulaciones.EstadoDePostulacion",
            PAQUETE_BASE + ".postulaciones.Trabajo",
            PAQUETE_BASE + ".postulaciones.EstadoDeTrabajo",
            PAQUETE_BASE + ".postulaciones.Calificacion",
            PAQUETE_BASE + ".postulaciones.CalificacionNueva",
            PAQUETE_BASE + ".postulaciones.PeriodoCalificado",
            PAQUETE_BASE + ".postulaciones.Etiqueta",
            PAQUETE_BASE + ".postulaciones.Postulante"
    );

    private static final Set<String> PUBLICOS_CATALOGOS = Set.of(
            PAQUETE_BASE + ".catalogos.Catalogos",
            PAQUETE_BASE + ".catalogos.CatalogoServicio"
    );

    @Test
    void nadieUsaClasesInternasDeCuentas() {
        validarFrontera("cuentas", PUBLICOS_CUENTAS);
    }

    @Test
    void nadieUsaClasesInternasDeOfertas() {
        validarFrontera("ofertas", PUBLICOS_OFERTAS);
    }

    @Test
    void nadieUsaClasesInternasDeEmparejamiento() {
        validarFrontera("emparejamiento", PUBLICOS_EMPAREJAMIENTO);
    }

    @Test
    void nadieUsaClasesInternasDePostulaciones() {
        validarFrontera("postulaciones", PUBLICOS_POSTULACIONES);
    }

    @Test
    void nadieUsaClasesInternasDeCatalogos() {
        validarFrontera("catalogos", PUBLICOS_CATALOGOS);
    }

    @Test
    void cuentasNoDependeDeOtrosModulosDeNegocio() {
        noClasses()
                .that().resideInAPackage("..camello.cuentas..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "..camello.ofertas..",
                        "..camello.emparejamiento..",
                        "..camello.postulaciones.."
                )
                .because("cuentas no debe depender de módulos superiores para evitar ciclos")
                .check(CLASES);
    }

    @Test
    void ofertasNoDependeDeEmparejamientoNiPostulaciones() {
        noClasses()
                .that().resideInAPackage("..camello.ofertas..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "..camello.emparejamiento..",
                        "..camello.postulaciones.."
                )
                .because("ofertas solo puede apoyarse en cuentas y catalogos")
                .check(CLASES);
    }

    @Test
    void emparejamientoNoDependeDePostulaciones() {
        noClasses()
                .that().resideInAPackage("..camello.emparejamiento..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "..camello.postulaciones.."
                )
                .because("postulaciones consume EmparejamientoApi; el sentido inverso formaría un ciclo")
                .check(CLASES);
    }

    private static void validarFrontera(String modulo, Set<String> permitidas) {
        noClasses()
                .that().resideOutsideOfPackage("..camello." + modulo + "..")
                .should().dependOnClassesThat(esClaseInternaDe(modulo, permitidas))
                .because("otros módulos solo pueden usar la interfaz pública de " + modulo)
                .check(CLASES);
    }

    private static DescribedPredicate<JavaClass> esClaseInternaDe(String modulo, Set<String> permitidas) {
        String paquete = PAQUETE_BASE + "." + modulo;
        return new DescribedPredicate<>("una clase interna del módulo " + modulo) {
            @Override
            public boolean test(JavaClass clase) {
                String pkg = clase.getPackageName();
                boolean pertenece = pkg.equals(paquete) || pkg.startsWith(paquete + ".");
                if (!pertenece) {
                    return false;
                }
                String nombre = clase.getName();
                for (String permitida : permitidas) {
                    if (nombre.equals(permitida) || nombre.startsWith(permitida + "$")) {
                        return false;
                    }
                }
                return true;
            }
        };
    }
}