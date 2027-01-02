package ec.edu.uce.camello.cuentas.dominio;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import ec.edu.uce.camello.cuentas.NegocioEditable;
import ec.edu.uce.camello.dominio.errores.CampoInvalido;
import ec.edu.uce.camello.dominio.errores.ErrorDeDatosInvalidos;
import ec.edu.uce.camello.dominio.errores.TextoInvalido;

/** Reglas del perfil del negocio: datos, promesas, estilo y revisión simulada. Sin Spring ni base de datos. */
public final class ReglasDePerfilNegocio {

    public static final int LONGITUD_MINIMA_NOMBRE = 2;
    public static final int LONGITUD_MAXIMA_NOMBRE = 80;
    public static final int LONGITUD_MINIMA_DIRECCION = 5;
    public static final int LONGITUD_MAXIMA_DIRECCION = 160;
    public static final int MINIMO_DE_BUSQUEDAS = 1;
    public static final int MAXIMO_DE_BUSQUEDAS = 15;
    public static final int LONGITUD_MAXIMA_BUSQUEDA = 24;
    public static final int ESTILOS_ELEGIDOS = 5;

    public static final List<String> ESTILOS = List.of(
            "EXPLICA_AL_INICIO",
            "DEJA_DESCUBRIR",
            "CON_MOVIMIENTO",
            "TRANQUILO",
            "BUSCA_EXPERIENCIA",
            "ENSENA_DESDE_CERO",
            "HORARIO_CONVERSABLE",
            "HORARIO_FIJO",
            "EN_EQUIPO",
            "A_TU_RITMO");
    public static final List<String> PROMESAS = List.of(
            "FALTAR_EN_EXAMENES",
            "DA_ALMUERZO",
            "PAGA_EL_MISMO_DIA");
    public static final List<String> REVISIONES = List.of("IDENTIDAD", "DIRECCION");

    private ReglasDePerfilNegocio() {
    }

    public record PerfilValidado(
            String nombreNegocio,
            String tipo,
            String barrio,
            String direccion,
            List<String> buscaAyudaEn,
            List<String> estilos,
            List<String> promesas,
            List<String> pideRevisionDe) {

        public PerfilValidado {
            buscaAyudaEn = List.copyOf(buscaAyudaEn);
            estilos = List.copyOf(estilos);
            promesas = List.copyOf(promesas);
            pideRevisionDe = List.copyOf(pideRevisionDe);
        }
    }

    public static PerfilValidado validar(
            NegocioEditable datos, Set<String> tiposValidos, Set<String> barriosValidos) {
        NegocioEditable entrada = datos == null
                ? new NegocioEditable(null, null, null, null, null, null, null, null)
                : datos;
        List<CampoInvalido> errores = new ArrayList<>();

        String nombre = leerNombre(entrada.nombreNegocio(), errores);
        String tipo = leerDelCatalogo(
                entrada.tipo(), tiposValidos, "tipo", "Elige el tipo de negocio.", errores);
        String barrio = leerDelCatalogo(
                entrada.barrio(), barriosValidos, "barrio", "Elige un barrio de Quito.", errores);
        String direccion = leerDireccion(entrada.direccion(), errores);
        List<String> buscaAyudaEn = leerBuscaAyudaEn(entrada.buscaAyudaEn(), errores);
        List<String> estilos = leerEstilos(entrada.estilos(), errores);
        List<String> promesas = leerPromesas(entrada.promesas(), errores);
        List<String> revisiones = leerRevisiones(entrada.pideRevisionDe(), errores);

        if (!errores.isEmpty()) {
            throw new ErrorDeDatosInvalidos(errores);
        }
        return new PerfilValidado(
                nombre, tipo, barrio, direccion, buscaAyudaEn, estilos, promesas, revisiones);
    }

    /**
     * En esta versión la revisión es simulada: pedirla deja el estado en revisión.
     * Un estado ya revisado no se pierde y una revisión pendiente no se descarta al editar.
     */
    public static EstadoDeRevision siguienteRevision(EstadoDeRevision actual, boolean pedida) {
        if (actual == null) {
            return pedida ? EstadoDeRevision.EN_REVISION : EstadoDeRevision.NO_PEDIDA;
        }
        if (!pedida || actual == EstadoDeRevision.REVISADA) {
            return actual;
        }
        return EstadoDeRevision.EN_REVISION;
    }

    private static String leerNombre(String nombre, List<CampoInvalido> errores) {
        String limpio = nombre == null ? "" : nombre.trim();
        if (TextoInvalido.contieneCaracterNulo(limpio)) {
            errores.add(new CampoInvalido("nombreNegocio", TextoInvalido.MENSAJE));
        } else if (limpio.isEmpty()) {
            errores.add(new CampoInvalido("nombreNegocio", "Escribe el nombre del negocio."));
        } else if (limpio.length() < LONGITUD_MINIMA_NOMBRE) {
            errores.add(new CampoInvalido(
                    "nombreNegocio", "El nombre del negocio lleva al menos 2 letras."));
        } else if (limpio.length() > LONGITUD_MAXIMA_NOMBRE) {
            errores.add(new CampoInvalido(
                    "nombreNegocio", "El nombre del negocio admite hasta 80 letras."));
        }
        return limpio;
    }

    private static String leerDelCatalogo(
            String valor, Set<String> validos, String campo, String mensaje, List<CampoInvalido> errores) {
        String limpio = valor == null ? "" : valor.trim();
        if (!validos.contains(limpio)) {
            errores.add(new CampoInvalido(campo, mensaje));
        }
        return limpio;
    }

    private static String leerDireccion(String direccion, List<CampoInvalido> errores) {
        String limpio = direccion == null ? "" : direccion.trim();
        if (TextoInvalido.contieneCaracterNulo(limpio)) {
            errores.add(new CampoInvalido("direccion", TextoInvalido.MENSAJE));
        } else if (limpio.isEmpty()) {
            errores.add(new CampoInvalido("direccion", "Escribe la dirección del local."));
        } else if (limpio.length() < LONGITUD_MINIMA_DIRECCION) {
            errores.add(new CampoInvalido("direccion", "La dirección lleva al menos 5 caracteres."));
        } else if (limpio.length() > LONGITUD_MAXIMA_DIRECCION) {
            errores.add(new CampoInvalido(
                    "direccion", "La dirección admite hasta 160 caracteres."));
        }
        return limpio;
    }

    private static List<String> leerBuscaAyudaEn(
            List<String> buscaAyudaEn, List<CampoInvalido> errores) {
        if (buscaAyudaEn == null || buscaAyudaEn.size() < MINIMO_DE_BUSQUEDAS) {
            errores.add(new CampoInvalido("buscaAyudaEn", "Elige al menos una ayuda que necesites."));
            return List.of();
        }
        if (buscaAyudaEn.size() > MAXIMO_DE_BUSQUEDAS) {
            errores.add(new CampoInvalido("buscaAyudaEn", "Puedes agregar hasta 15 ayudas."));
            return List.of();
        }
        List<String> limpias = new ArrayList<>();
        Set<String> vistas = new HashSet<>();
        boolean formatoInvalido = false;
        boolean repetida = false;
        boolean caracterInvalido = false;
        for (String valor : buscaAyudaEn) {
            String limpia = valor == null ? "" : valor.trim();
            if (TextoInvalido.contieneCaracterNulo(limpia)) {
                caracterInvalido = true;
                continue;
            }
            if (limpia.isEmpty() || limpia.length() > LONGITUD_MAXIMA_BUSQUEDA) {
                formatoInvalido = true;
                continue;
            }
            if (!vistas.add(limpia.toLowerCase(Locale.ROOT))) {
                repetida = true;
                continue;
            }
            limpias.add(limpia);
        }
        if (caracterInvalido) {
            errores.add(new CampoInvalido("buscaAyudaEn", TextoInvalido.MENSAJE));
        } else {
            if (formatoInvalido) {
                errores.add(new CampoInvalido("buscaAyudaEn", "Cada ayuda lleva de 1 a 24 caracteres."));
            }
            if (repetida) {
                errores.add(new CampoInvalido("buscaAyudaEn", "No repitas lo que buscas."));
            }
        }
        return limpias;
    }

    private static List<String> leerEstilos(List<String> estilos, List<CampoInvalido> errores) {
        if (estilos == null || estilos.size() != ESTILOS_ELEGIDOS) {
            errores.add(new CampoInvalido("estilos", "Elige exactamente 5 estilos de trabajo."));
            return List.of();
        }
        List<String> limpias = new ArrayList<>();
        Set<String> vistas = new HashSet<>();
        boolean desconocido = false;
        boolean repetido = false;
        for (String estilo : estilos) {
            String limpio = estilo == null ? "" : estilo.trim();
            if (!ESTILOS.contains(limpio)) {
                desconocido = true;
                continue;
            }
            if (!vistas.add(limpio)) {
                repetido = true;
                continue;
            }
            limpias.add(limpio);
        }
        if (desconocido) {
            errores.add(new CampoInvalido("estilos", "Elige estilos de la lista."));
        }
        if (repetido) {
            errores.add(new CampoInvalido("estilos", "No repitas estilos."));
        }
        return limpias;
    }

    private static List<String> leerPromesas(List<String> promesas, List<CampoInvalido> errores) {
        if (promesas == null) {
            errores.add(new CampoInvalido(
                    "promesas", "Envía tus promesas; si no tienes, envía una lista vacía."));
            return List.of();
        }
        List<String> limpias = new ArrayList<>();
        Set<String> vistas = new HashSet<>();
        boolean desconocida = false;
        boolean repetida = false;
        for (String promesa : promesas) {
            String limpia = promesa == null ? "" : promesa.trim();
            if (!PROMESAS.contains(limpia)) {
                desconocida = true;
                continue;
            }
            if (!vistas.add(limpia)) {
                repetida = true;
                continue;
            }
            limpias.add(limpia);
        }
        if (desconocida) {
            errores.add(new CampoInvalido("promesas", "Elige promesas de la lista."));
        }
        if (repetida) {
            errores.add(new CampoInvalido("promesas", "No repitas promesas."));
        }
        return limpias;
    }

    private static List<String> leerRevisiones(
            List<String> pideRevisionDe, List<CampoInvalido> errores) {
        if (pideRevisionDe == null || pideRevisionDe.isEmpty()) {
            return List.of();
        }
        List<String> limpias = new ArrayList<>();
        Set<String> vistas = new HashSet<>();
        boolean desconocida = false;
        boolean repetida = false;
        for (String revision : pideRevisionDe) {
            String limpia = revision == null ? "" : revision.trim();
            if (!REVISIONES.contains(limpia)) {
                desconocida = true;
                continue;
            }
            if (!vistas.add(limpia)) {
                repetida = true;
                continue;
            }
            limpias.add(limpia);
        }
        if (desconocida) {
            errores.add(new CampoInvalido(
                    "pideRevisionDe", "Elige si quieres revisar la identidad o la dirección."));
        }
        if (repetida) {
            errores.add(new CampoInvalido(
                    "pideRevisionDe", "No repitas la misma revisión."));
        }
        return limpias;
    }
}
