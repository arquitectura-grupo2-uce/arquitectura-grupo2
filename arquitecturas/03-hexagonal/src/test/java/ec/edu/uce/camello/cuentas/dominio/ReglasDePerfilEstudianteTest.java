package ec.edu.uce.camello.cuentas.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import ec.edu.uce.camello.cuentas.Clase;
import ec.edu.uce.camello.dominio.cuentas.ClaseDelEstudiante;
import ec.edu.uce.camello.cuentas.EstudianteEditable;
import ec.edu.uce.camello.dominio.errores.CampoInvalido;
import ec.edu.uce.camello.dominio.errores.CodigoDeError;
import ec.edu.uce.camello.dominio.errores.ErrorDeDatosInvalidos;

/** Reglas puras del perfil del estudiante: sin Spring ni base de datos. */
class ReglasDePerfilEstudianteTest {

    private static final LocalDate HOY = LocalDate.of(2026, 12, 27);
    private static final Set<String> CARRERAS = Set.of("Sistemas de Información", "Pedagogía");
    private static final Set<String> BARRIOS = Set.of("La Gasca", "Miraflores", "La Floresta");
    private static final Map<String, Integer> APARICIONES = Map.of(
            "ARREGLAR", 3, "ENSENAR", 2, "CREAR", 2, "ORGANIZAR", 3, "ATENDER", 2);
    private static final List<String> ELECCIONES =
            List.of("ARREGLAR", "ENSENAR", "CREAR", "ORGANIZAR", "ATENDER", "ARREGLAR");

    @Test
    void validaUnPerfilCompletoYNormalizaLosTextos() {
        EstudianteEditable datos = new EstudianteEditable(
                "  Sistemas de Información  ",
                7,
                "2004-05-10",
                List.of(" Computadoras ", "Páginas web"),
                "  La Floresta  ",
                List.of(
                        new Clase("LUNES", "08:00", "10:00", "  Programación Web  "),
                        new Clase("MARTES", "10:00", "11:30", "   ")),
                ELECCIONES);

        ReglasDePerfilEstudiante.PerfilValidado perfil = validar(datos);

        assertThat(perfil.carrera()).isEqualTo("Sistemas de Información");
        assertThat(perfil.semestre()).isEqualTo(7);
        assertThat(perfil.fechaNacimiento()).isEqualTo(LocalDate.of(2004, 5, 10));
        assertThat(perfil.sector()).isEqualTo("La Floresta");
        assertThat(perfil.habilidades()).containsExactly("Computadoras", "Páginas web");
        assertThat(perfil.clases()).containsExactly(
                new ClaseDelEstudiante(
                        "LUNES", LocalTime.of(8, 0), LocalTime.of(10, 0), "Programación Web"),
                new ClaseDelEstudiante(
                        "MARTES", LocalTime.of(10, 0), LocalTime.of(11, 30), null));
        assertThat(perfil.elecciones()).containsExactlyElementsOf(ELECCIONES);
    }

    @Test
    void elSectorEsOpcionalYDebeSerUnBarrioDelCatalogo() {
        assertThat(validar(conSector(null)).sector()).isNull();
        assertThat(validar(conSector("")).sector()).isNull();
        assertThat(validar(conSector("   ")).sector()).isNull();
        assertCampo(conSector("Marte"), "sector");
    }

    @Test
    void exigeCarreraDelCatalogoYSemestreDelUnoAlDiez() {
        assertCampo(perfil("Carrera Inventada", 5, "2004-05-10"), "carrera");
        assertCampo(perfil("", 5, "2004-05-10"), "carrera");
        assertCampo(perfil("Sistemas de Información", 0, "2004-05-10"), "semestre");
        assertCampo(perfil("Sistemas de Información", 11, "2004-05-10"), "semestre");
        assertCampo(perfil("Sistemas de Información", null, "2004-05-10"), "semestre");
        assertThat(validar(perfil("Sistemas de Información", 10, "2004-05-10")).semestre())
                .isEqualTo(10);
    }

    @Test
    void exigeFechaDeNacimientoRealYNoFutura() {
        assertCampo(perfil("Sistemas de Información", 5, "2004-02-30"), "fechaNacimiento");
        assertCampo(perfil("Sistemas de Información", 5, "2999-01-01"), "fechaNacimiento");
        assertCampo(perfil("Sistemas de Información", 5, "1899-12-31"), "fechaNacimiento");
        assertCampo(perfil("Sistemas de Información", 5, null), "fechaNacimiento");
        assertThat(validar(perfil("Sistemas de Información", 5, "2026-12-27"))
                .fechaNacimiento()).isEqualTo(HOY);
    }

    @Test
    void exigeDeDosAQuinceHabilidadesUnicas() {
        assertCampo(conHabilidades(List.of("Solo una")), "habilidades");
        assertCampo(conHabilidades(null), "habilidades");
        assertCampo(conHabilidades(List.of("a", "Excel")), "habilidades");
        assertCampo(conHabilidades(List.of("  ", "Excel")), "habilidades");
        assertCampo(conHabilidades(List.of("x".repeat(25), "Excel")), "habilidades");
        assertCampo(conHabilidades(List.of("Excel", " excel ")), "habilidades");

        List<String> quince = IntStream.rangeClosed(1, 15)
                .mapToObj(numero -> "Habilidad " + numero)
                .toList();
        assertThat(validar(conHabilidades(quince)).habilidades()).hasSize(15);

        List<String> dieciseis = IntStream.rangeClosed(1, 16)
                .mapToObj(numero -> "Habilidad " + numero)
                .toList();
        assertCampo(conHabilidades(dieciseis), "habilidades");
    }

    @Test
    void rechazaUnHorarioConMasDeCuarentaClases() {
        List<Clase> cuarentaYUna = IntStream.range(0, 41)
                .mapToObj(numero -> new Clase("LUNES", "08:00", "08:30", null))
                .toList();
        assertCampo(conClases(cuarentaYUna), "clases");
    }

    @Test
    void rechazaDiaHoraMateriaYRangoInvalidosEnLasClases() {
        assertCampo(conClases(List.of(new Clase("FESTIVO", "08:00", "10:00", null))), "clases");
        assertCampo(conClases(List.of(new Clase(null, "08:00", "10:00", null))), "clases");
        assertCampo(conClases(List.of(new Clase("LUNES", "09:15", "10:00", null))), "clases");
        assertCampo(conClases(List.of(new Clase("LUNES", "24:00", "01:00", null))), "clases");
        assertCampo(conClases(List.of(new Clase("LUNES", "9:00", "10:00", null))), "clases");
        assertCampo(conClases(List.of(new Clase("LUNES", "10:00", "10:00", null))), "clases");
        assertCampo(conClases(List.of(new Clase("LUNES", "11:00", "09:00", null))), "clases");
        assertCampo(conClases(List.of(new Clase("LUNES", "08:00", "10:00", "x".repeat(61)))), "clases");
        assertCampo(conClases(null), "clases");
    }

    @Test
    void rechazaElCaracterNuloEnHabilidadesYMateria() {
        String nulo = "\0";
        assertThatThrownBy(() -> validar(conHabilidades(List.of("Computa" + nulo + "doras", "Excel"))))
                .isInstanceOfSatisfying(ErrorDeDatosInvalidos.class, error -> {
                    assertThat(error.codigo()).isEqualTo(CodigoDeError.DATOS_INVALIDOS);
                    assertThat(error.campos()).containsExactly(
                            new CampoInvalido("habilidades", "El texto contiene un carácter no permitido."));
                });
        assertThatThrownBy(() -> validar(conClases(List.of(
                new Clase("LUNES", "08:00", "10:00", "Programa" + nulo + "ción Web")))))
                .isInstanceOfSatisfying(ErrorDeDatosInvalidos.class, error -> {
                    assertThat(error.codigo()).isEqualTo(CodigoDeError.DATOS_INVALIDOS);
                    assertThat(error.campos()).containsExactly(
                            new CampoInvalido("clases", "El texto contiene un carácter no permitido."));
                });
    }

    @Test
    void rechazaClasesQueSeCruzanElMismoDia() {
        List<Clase> cruce = List.of(
                new Clase("LUNES", "08:00", "10:00", "Programación Web"),
                new Clase("LUNES", "09:00", "11:00", "Bases de Datos"));

        assertThatThrownBy(() -> validar(conClases(cruce)))
                .isInstanceOfSatisfying(ErrorDeDatosInvalidos.class, error -> {
                    assertThat(error.codigo()).isEqualTo(CodigoDeError.DATOS_INVALIDOS);
                    assertThat(error.campos()).hasSize(1);
                    assertThat(error.campos().getFirst().campo()).isEqualTo("clases");
                    assertThat(error.campos().getFirst().mensaje()).contains("se cruza");
                });
    }

    @Test
    void permiteClasesQueSeTocanEnElBordeOEnDiasDistintos() {
        List<Clase> validas = List.of(
                new Clase("LUNES", "08:00", "10:00", "Programación Web"),
                new Clase("LUNES", "10:00", "12:00", "Bases de Datos"),
                new Clase("MARTES", "08:00", "10:00", "Redes"));

        assertThat(validar(conClases(validas)).clases()).hasSize(3);
    }

    @Test
    void exigeSeisEleccionesValidasSinSuperarLasAparicionesDelJuego() {
        assertCampo(conElecciones(null), "elecciones");
        assertCampo(conElecciones(List.of(
                "ARREGLAR", "ENSENAR", "CREAR", "ORGANIZAR", "ATENDER")), "elecciones");
        assertCampo(conElecciones(List.of(
                "ARREGLAR", "ENSENAR", "CREAR", "ORGANIZAR", "ATENDER", "CANTAR")), "elecciones");
        assertCampo(conElecciones(List.of(
                "ARREGLAR", "ENSENAR", "CREAR", "ORGANIZAR", "ATENDER", "ARREGLAR", "CREAR")),
                "elecciones");

        assertCampo(conElecciones(List.of(
                "ARREGLAR", "ARREGLAR", "ARREGLAR", "ARREGLAR", "ARREGLAR", "ARREGLAR")),
                "elecciones");
        assertCampo(conElecciones(List.of(
                "ARREGLAR", "ARREGLAR", "ARREGLAR", "ARREGLAR", "ENSENAR", "CREAR")),
                "elecciones");
        assertCampo(conElecciones(List.of(
                "ENSENAR", "ENSENAR", "ENSENAR", "CREAR", "ORGANIZAR", "ATENDER")),
                "elecciones");
        assertCampo(conElecciones(List.of(
                "CREAR", "CREAR", "CREAR", "ENSENAR", "ORGANIZAR", "ATENDER")),
                "elecciones");
        assertCampo(conElecciones(List.of(
                "ORGANIZAR", "ORGANIZAR", "ORGANIZAR", "ORGANIZAR", "ENSENAR", "CREAR")),
                "elecciones");
        assertCampo(conElecciones(List.of(
                "ATENDER", "ATENDER", "ATENDER", "ENSENAR", "CREAR", "ORGANIZAR")),
                "elecciones");

        List<String> enElMaximo = List.of(
                "ARREGLAR", "ARREGLAR", "ARREGLAR", "ENSENAR", "ENSENAR", "CREAR");
        assertThat(validar(conElecciones(enElMaximo)).elecciones())
                .containsExactlyElementsOf(enElMaximo);
        assertThat(validar(conElecciones(ELECCIONES)).elecciones())
                .containsExactlyElementsOf(ELECCIONES);
    }

    @Test
    void juntaLosErroresDeLosCamposObligatoriosEnUnaSolaRespuesta() {
        assertThatThrownBy(() -> validar(new EstudianteEditable(null, null, null, null, null, null, null)))
                .isInstanceOfSatisfying(ErrorDeDatosInvalidos.class, error -> {
                    assertThat(error.codigo()).isEqualTo(CodigoDeError.DATOS_INVALIDOS);
                    assertThat(error.campos())
                            .extracting(CampoInvalido::campo)
                            .containsExactlyInAnyOrder(
                                    "carrera", "semestre", "fechaNacimiento",
                                    "habilidades", "clases", "elecciones");
                });
    }

    private static ReglasDePerfilEstudiante.PerfilValidado validar(EstudianteEditable datos) {
        return ReglasDePerfilEstudiante.validar(datos, CARRERAS, BARRIOS, APARICIONES, HOY);
    }

    private static void assertCampo(EstudianteEditable datos, String campo) {
        assertThatThrownBy(() -> validar(datos))
                .isInstanceOfSatisfying(ErrorDeDatosInvalidos.class, error -> {
                    assertThat(error.codigo()).isEqualTo(CodigoDeError.DATOS_INVALIDOS);
                    assertThat(error.campos()).extracting(CampoInvalido::campo).contains(campo);
                });
    }

    private static EstudianteEditable perfil(String carrera, Integer semestre, String fecha) {
        return new EstudianteEditable(
                carrera,
                semestre,
                fecha,
                List.of("Computadoras", "Excel"),
                null,
                List.of(),
                ELECCIONES);
    }

    private static EstudianteEditable conSector(String sector) {
        return new EstudianteEditable(
                "Sistemas de Información", 7, "2004-05-10",
                List.of("Computadoras", "Excel"), sector, List.of(), ELECCIONES);
    }

    private static EstudianteEditable conHabilidades(List<String> habilidades) {
        return new EstudianteEditable(
                "Sistemas de Información", 7, "2004-05-10",
                habilidades, null, List.of(), ELECCIONES);
    }

    private static EstudianteEditable conClases(List<Clase> clases) {
        return new EstudianteEditable(
                "Sistemas de Información", 7, "2004-05-10",
                List.of("Computadoras", "Excel"), null, clases, ELECCIONES);
    }

    private static EstudianteEditable conElecciones(List<String> elecciones) {
        return new EstudianteEditable(
                "Sistemas de Información", 7, "2004-05-10",
                List.of("Computadoras", "Excel"), null, List.of(), elecciones);
    }
}
