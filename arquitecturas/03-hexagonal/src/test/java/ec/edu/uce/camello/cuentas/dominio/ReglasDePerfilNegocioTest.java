package ec.edu.uce.camello.cuentas.dominio;

import static ec.edu.uce.camello.cuentas.dominio.EstadoDeRevision.EN_REVISION;
import static ec.edu.uce.camello.cuentas.dominio.EstadoDeRevision.NO_PEDIDA;
import static ec.edu.uce.camello.cuentas.dominio.EstadoDeRevision.REVISADA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import ec.edu.uce.camello.cuentas.NegocioEditable;
import ec.edu.uce.camello.dominio.errores.CampoInvalido;
import ec.edu.uce.camello.dominio.errores.CodigoDeError;
import ec.edu.uce.camello.dominio.errores.ErrorDeDatosInvalidos;

/** Reglas puras del perfil del negocio: sin Spring ni base de datos. */
class ReglasDePerfilNegocioTest {

    private static final Set<String> TIPOS = Set.of(
            "Librería", "Cafetería", "Minimarket", "Academia", "Consultorio",
            "Farmacia", "Oficina", "Taller", "Otro");
    private static final Set<String> BARRIOS = Set.of("La Gasca", "Miraflores", "La Floresta", "Santa Clara");
    private static final List<String> ESTILOS = List.of(
            "EXPLICA_AL_INICIO",
            "TRANQUILO",
            "ENSENA_DESDE_CERO",
            "HORARIO_CONVERSABLE",
            "EN_EQUIPO");
    private static final List<String> PROMESAS = List.of("FALTAR_EN_EXAMENES", "DA_ALMUERZO");

    @Test
    void validaUnPerfilCompletoYNormalizaLosTextos() {
        NegocioEditable datos = new NegocioEditable(
                "  Librería El Portal  ",
                "  Librería  ",
                "  La Floresta  ",
                List.of(" Computadoras ", " Inventario "),
                List.of(
                        " EXPLICA_AL_INICIO ", "TRANQUILO", "ENSENA_DESDE_CERO",
                        "HORARIO_CONVERSABLE", "EN_EQUIPO"),
                List.of(" FALTAR_EN_EXAMENES ", "DA_ALMUERZO"),
                "  Calle de ejemplo N24-10  ",
                List.of(" IDENTIDAD ", "DIRECCION"));

        ReglasDePerfilNegocio.PerfilValidado perfil = validar(datos);

        assertThat(perfil.nombreNegocio()).isEqualTo("Librería El Portal");
        assertThat(perfil.tipo()).isEqualTo("Librería");
        assertThat(perfil.barrio()).isEqualTo("La Floresta");
        assertThat(perfil.buscaAyudaEn()).containsExactly("Computadoras", "Inventario");
        assertThat(perfil.estilos()).containsExactlyElementsOf(ESTILOS);
        assertThat(perfil.promesas()).containsExactly("FALTAR_EN_EXAMENES", "DA_ALMUERZO");
        assertThat(perfil.direccion()).isEqualTo("Calle de ejemplo N24-10");
        assertThat(perfil.pideRevisionDe()).containsExactly("IDENTIDAD", "DIRECCION");
    }

    @Test
    void exigeNombreDeDosAOchentaLetras() {
        assertCampo(conNombre(null), "nombreNegocio");
        assertCampo(conNombre(""), "nombreNegocio");
        assertCampo(conNombre("   "), "nombreNegocio");
        assertCampo(conNombre("a"), "nombreNegocio");
        assertCampo(conNombre("  a  "), "nombreNegocio");
        assertCampo(conNombre("a".repeat(81)), "nombreNegocio");

        assertThat(validar(conNombre("  Ab  ")).nombreNegocio()).isEqualTo("Ab");
        assertThat(validar(conNombre("a".repeat(80))).nombreNegocio()).hasSize(80);
    }

    @Test
    void exigeTipoYBarrioDelCatalogo() {
        assertCampo(conTipo(null), "tipo");
        assertCampo(conTipo(""), "tipo");
        assertCampo(conTipo("Ferretería"), "tipo");
        assertCampo(conBarrio(null), "barrio");
        assertCampo(conBarrio(""), "barrio");
        assertCampo(conBarrio("Marte"), "barrio");

        assertThat(validar(conTipo("  Minimarket  ")).tipo()).isEqualTo("Minimarket");
        assertThat(validar(conTipo("  Farmacia  ")).tipo()).isEqualTo("Farmacia");
        assertThat(validar(conTipo("  Taller  ")).tipo()).isEqualTo("Taller");
        assertThat(validar(conBarrio("  La Gasca  ")).barrio()).isEqualTo("La Gasca");
        assertThat(validar(conBarrio("  Santa Clara  ")).barrio()).isEqualTo("Santa Clara");
    }

    @Test
    void exigeDireccionDeCincoACientoSesentaCaracteres() {
        assertCampo(conDireccion(null), "direccion");
        assertCampo(conDireccion(""), "direccion");
        assertCampo(conDireccion("   "), "direccion");
        assertCampo(conDireccion("Casa"), "direccion");
        assertCampo(conDireccion("x".repeat(161)), "direccion");

        assertThat(validar(conDireccion("  Calle  ")).direccion()).isEqualTo("Calle");
        assertThat(validar(conDireccion("x".repeat(160))).direccion()).hasSize(160);
        assertThat(validar(conDireccion("  " + "x".repeat(160) + "  ")).direccion()).hasSize(160);
    }

    @Test
    void exigeDeUnaAQuinceAyudasUnicasSinDistinguirMayusculas() {
        assertCampo(conBuscaAyudaEn(null), "buscaAyudaEn");
        assertCampo(conBuscaAyudaEn(List.of()), "buscaAyudaEn");
        assertCampo(conBuscaAyudaEn(List.of("Computadoras", " computadoras ")), "buscaAyudaEn");
        assertCampo(conBuscaAyudaEn(List.of("Excel", "EXCEL")), "buscaAyudaEn");
        assertCampo(conBuscaAyudaEn(List.of("Páginas web", "PÁGINAS WEB")), "buscaAyudaEn");
        assertCampo(conBuscaAyudaEn(List.of("  ")), "buscaAyudaEn");
        assertCampo(conBuscaAyudaEn(List.of("x".repeat(25))), "buscaAyudaEn");

        List<String> quince = IntStream.rangeClosed(1, 15)
                .mapToObj(numero -> "Ayuda " + numero)
                .toList();
        assertThat(validar(conBuscaAyudaEn(quince)).buscaAyudaEn()).hasSize(15);

        List<String> dieciseis = IntStream.rangeClosed(1, 16)
                .mapToObj(numero -> "Ayuda " + numero)
                .toList();
        assertCampo(conBuscaAyudaEn(dieciseis), "buscaAyudaEn");

        assertThat(validar(conBuscaAyudaEn(List.of("  Computadoras  "))).buscaAyudaEn())
                .containsExactly("Computadoras");
        assertThat(validar(conBuscaAyudaEn(List.of("x".repeat(24)))).buscaAyudaEn())
                .containsExactly("x".repeat(24));
    }

    @Test
    void exigeExactamenteCincoEstilosValidosYSinRepetir() {
        assertCampo(conEstilos(null), "estilos");
        assertCampo(conEstilos(List.of(
                "EXPLICA_AL_INICIO", "TRANQUILO", "ENSENA_DESDE_CERO", "EN_EQUIPO")), "estilos");
        assertCampo(conEstilos(List.of(
                "EXPLICA_AL_INICIO", "TRANQUILO", "ENSENA_DESDE_CERO",
                "HORARIO_CONVERSABLE", "EN_EQUIPO", "A_TU_RITMO")), "estilos");
        assertCampo(conEstilos(List.of(
                "EXPLICA_AL_INICIO", "TRANQUILO", "TRANQUILO",
                "HORARIO_CONVERSABLE", "EN_EQUIPO")), "estilos");
        assertCampo(conEstilos(List.of(
                "EXPLICA_AL_INICIO", "TRANQUILO", "ENSENA_DESDE_CERO",
                "HORARIO_CONVERSABLE", "ESTILO_INVENTADO")), "estilos");
        assertCampo(conEstilos(List.of(
                "EXPLICA_AL_INICIO", "TRANQUILO", "ENSENA_DESDE_CERO",
                "HORARIO_CONVERSABLE", "  ")), "estilos");

        assertThat(validar(conEstilos(ESTILOS)).estilos()).containsExactlyElementsOf(ESTILOS);
    }

    @Test
    void aceptaPromesasUnicasDelCatalogoIncluidaLaListaVacia() {
        assertCampo(conPromesas(null), "promesas");
        assertCampo(conPromesas(List.of("DA_ALMUERZO", "DA_ALMUERZO")), "promesas");
        assertCampo(conPromesas(List.of("PAGAR_EXTRA")), "promesas");
        assertCampo(conPromesas(List.of("  ")), "promesas");

        assertThat(validar(conPromesas(List.of())).promesas()).isEmpty();
        assertThat(validar(conPromesas(List.of("DA_ALMUERZO"))).promesas())
                .containsExactly("DA_ALMUERZO");
        assertThat(validar(conPromesas(List.of(
                "FALTAR_EN_EXAMENES", "DA_ALMUERZO", "PAGA_EL_MISMO_DIA"))).promesas())
                .hasSize(3);
    }

    @Test
    void laRevisionPedidaEsOpcionalYUsaSoloIdentidadODireccion() {
        assertThat(validar(conRevisiones(null)).pideRevisionDe()).isEmpty();
        assertThat(validar(conRevisiones(List.of())).pideRevisionDe()).isEmpty();
        assertThat(validar(conRevisiones(List.of("IDENTIDAD"))).pideRevisionDe())
                .containsExactly("IDENTIDAD");
        assertThat(validar(conRevisiones(List.of(" DIRECCION "))).pideRevisionDe())
                .containsExactly("DIRECCION");

        assertCampo(conRevisiones(List.of("IDENTIDAD", "IDENTIDAD")), "pideRevisionDe");
        assertCampo(conRevisiones(List.of("DOCUMENTO")), "pideRevisionDe");
        assertCampo(conRevisiones(List.of("  ")), "pideRevisionDe");
    }

    @Test
    void rechazaElCaracterNuloEnNombreDireccionYBuscaAyudaEn() {
        String nulo = "\0";
        assertCaracterNulo(conNombre("Librería" + nulo + " El Portal"), "nombreNegocio");
        assertCaracterNulo(conDireccion("Calle" + nulo + " de ejemplo N24-10"), "direccion");
        assertCaracterNulo(conBuscaAyudaEn(List.of("Computa" + nulo + "doras")), "buscaAyudaEn");
    }

    @Test
    void juntaLosErroresDeLosCamposObligatoriosEnUnaSolaRespuesta() {
        assertThatThrownBy(() -> ReglasDePerfilNegocio.validar(null, TIPOS, BARRIOS))
                .isInstanceOfSatisfying(ErrorDeDatosInvalidos.class, error -> {
                    assertThat(error.codigo()).isEqualTo(CodigoDeError.DATOS_INVALIDOS);
                    assertThat(error.campos())
                            .extracting(CampoInvalido::campo)
                            .containsExactlyInAnyOrder(
                                    "nombreNegocio", "tipo", "barrio", "direccion",
                                    "buscaAyudaEn", "estilos", "promesas");
                });
    }

    @Test
    void laRevisionSimuladaAvanzaSinPerderLoYaAlcanzado() {
        assertThat(ReglasDePerfilNegocio.siguienteRevision(null, false)).isEqualTo(NO_PEDIDA);
        assertThat(ReglasDePerfilNegocio.siguienteRevision(null, true)).isEqualTo(EN_REVISION);
        assertThat(ReglasDePerfilNegocio.siguienteRevision(NO_PEDIDA, false)).isEqualTo(NO_PEDIDA);
        assertThat(ReglasDePerfilNegocio.siguienteRevision(NO_PEDIDA, true)).isEqualTo(EN_REVISION);
        assertThat(ReglasDePerfilNegocio.siguienteRevision(EN_REVISION, false)).isEqualTo(EN_REVISION);
        assertThat(ReglasDePerfilNegocio.siguienteRevision(EN_REVISION, true)).isEqualTo(EN_REVISION);
        assertThat(ReglasDePerfilNegocio.siguienteRevision(REVISADA, false)).isEqualTo(REVISADA);
        assertThat(ReglasDePerfilNegocio.siguienteRevision(REVISADA, true)).isEqualTo(REVISADA);
    }

    private static ReglasDePerfilNegocio.PerfilValidado validar(NegocioEditable datos) {
        return ReglasDePerfilNegocio.validar(datos, TIPOS, BARRIOS);
    }

    private static void assertCampo(NegocioEditable datos, String campo) {
        assertThatThrownBy(() -> validar(datos))
                .isInstanceOfSatisfying(ErrorDeDatosInvalidos.class, error -> {
                    assertThat(error.codigo()).isEqualTo(CodigoDeError.DATOS_INVALIDOS);
                    assertThat(error.campos()).extracting(CampoInvalido::campo).contains(campo);
                });
    }

    private static void assertCaracterNulo(NegocioEditable datos, String campo) {
        assertThatThrownBy(() -> validar(datos))
                .isInstanceOfSatisfying(ErrorDeDatosInvalidos.class, error -> {
                    assertThat(error.codigo()).isEqualTo(CodigoDeError.DATOS_INVALIDOS);
                    assertThat(error.campos()).containsExactly(
                            new CampoInvalido(campo, "El texto contiene un carácter no permitido."));
                });
    }

    private static NegocioEditable negocio() {
        return new NegocioEditable(
                "Librería El Portal",
                "Librería",
                "La Floresta",
                List.of("Computadoras", "Inventario"),
                ESTILOS,
                PROMESAS,
                "Calle de ejemplo N24-10",
                List.of("IDENTIDAD"));
    }

    private static NegocioEditable conNombre(String nombre) {
        NegocioEditable base = negocio();
        return new NegocioEditable(
                nombre, base.tipo(), base.barrio(), base.buscaAyudaEn(), base.estilos(),
                base.promesas(), base.direccion(), base.pideRevisionDe());
    }

    private static NegocioEditable conTipo(String tipo) {
        NegocioEditable base = negocio();
        return new NegocioEditable(
                base.nombreNegocio(), tipo, base.barrio(), base.buscaAyudaEn(), base.estilos(),
                base.promesas(), base.direccion(), base.pideRevisionDe());
    }

    private static NegocioEditable conBarrio(String barrio) {
        NegocioEditable base = negocio();
        return new NegocioEditable(
                base.nombreNegocio(), base.tipo(), barrio, base.buscaAyudaEn(), base.estilos(),
                base.promesas(), base.direccion(), base.pideRevisionDe());
    }

    private static NegocioEditable conDireccion(String direccion) {
        NegocioEditable base = negocio();
        return new NegocioEditable(
                base.nombreNegocio(), base.tipo(), base.barrio(), base.buscaAyudaEn(),
                base.estilos(), base.promesas(), direccion, base.pideRevisionDe());
    }

    private static NegocioEditable conBuscaAyudaEn(List<String> buscaAyudaEn) {
        NegocioEditable base = negocio();
        return new NegocioEditable(
                base.nombreNegocio(), base.tipo(), base.barrio(), buscaAyudaEn, base.estilos(),
                base.promesas(), base.direccion(), base.pideRevisionDe());
    }

    private static NegocioEditable conEstilos(List<String> estilos) {
        NegocioEditable base = negocio();
        return new NegocioEditable(
                base.nombreNegocio(), base.tipo(), base.barrio(), base.buscaAyudaEn(), estilos,
                base.promesas(), base.direccion(), base.pideRevisionDe());
    }

    private static NegocioEditable conPromesas(List<String> promesas) {
        NegocioEditable base = negocio();
        return new NegocioEditable(
                base.nombreNegocio(), base.tipo(), base.barrio(), base.buscaAyudaEn(),
                base.estilos(), promesas, base.direccion(), base.pideRevisionDe());
    }

    private static NegocioEditable conRevisiones(List<String> pideRevisionDe) {
        NegocioEditable base = negocio();
        return new NegocioEditable(
                base.nombreNegocio(), base.tipo(), base.barrio(), base.buscaAyudaEn(),
                base.estilos(), base.promesas(), base.direccion(), pideRevisionDe);
    }
}
