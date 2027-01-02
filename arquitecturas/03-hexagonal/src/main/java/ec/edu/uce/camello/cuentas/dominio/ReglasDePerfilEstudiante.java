package ec.edu.uce.camello.cuentas.dominio;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import ec.edu.uce.camello.cuentas.Clase;
import ec.edu.uce.camello.dominio.cuentas.ClaseDelEstudiante;
import ec.edu.uce.camello.cuentas.EstudianteEditable;
import ec.edu.uce.camello.dominio.errores.CampoInvalido;
import ec.edu.uce.camello.dominio.errores.ErrorDeDatosInvalidos;
import ec.edu.uce.camello.dominio.errores.TextoInvalido;

/** Reglas del perfil del estudiante: carrera, habilidades, horario, gustos y sector. Sin Spring ni base de datos. */
public final class ReglasDePerfilEstudiante {

    public static final int MINIMO_DE_HABILIDADES = 2;
    public static final int MAXIMO_DE_HABILIDADES = 15;
    public static final int LONGITUD_MAXIMA_HABILIDAD = 24;
    public static final int MAXIMO_DE_CLASES = 40;
    public static final int LONGITUD_MAXIMA_MATERIA = 60;
    public static final int RONDAS_DEL_JUEGO = 6;

    private static final Pattern HORA = Pattern.compile("^([01]\\d|2[0-3]):(00|30)$");
    private static final Pattern FECHA = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");
    private static final LocalDate PRIMERA_FECHA = LocalDate.of(1900, 1, 1);
    private static final Map<String, String> DIAS = Map.of(
            "LUNES", "lunes",
            "MARTES", "martes",
            "MIERCOLES", "miércoles",
            "JUEVES", "jueves",
            "VIERNES", "viernes",
            "SABADO", "sábado",
            "DOMINGO", "domingo");

    private ReglasDePerfilEstudiante() {
    }

    public record PerfilValidado(
            String carrera,
            int semestre,
            LocalDate fechaNacimiento,
            String sector,
            List<String> habilidades,
            List<ClaseDelEstudiante> clases,
            List<String> elecciones) {

        public PerfilValidado {
            habilidades = List.copyOf(habilidades);
            clases = List.copyOf(clases);
            elecciones = List.copyOf(elecciones);
        }
    }

    public static PerfilValidado validar(
            EstudianteEditable datos,
            Set<String> carrerasValidas,
            Set<String> barriosValidos,
            Map<String, Integer> aparicionesPorGusto,
            LocalDate hoy) {
        EstudianteEditable entrada = datos == null
                ? new EstudianteEditable(null, null, null, null, null, null, null)
                : datos;
        List<CampoInvalido> errores = new ArrayList<>();

        String carrera = leerCarrera(entrada.carrera(), carrerasValidas, errores);
        Integer semestre = leerSemestre(entrada.semestre(), errores);
        LocalDate fechaNacimiento = leerFechaDeNacimiento(entrada.fechaNacimiento(), hoy, errores);
        List<String> habilidades = leerHabilidades(entrada.habilidades(), errores);
        String sector = leerSector(entrada.sector(), barriosValidos, errores);
        List<ClaseDelEstudiante> clases = leerClases(entrada.clases(), errores);
        List<String> elecciones = leerElecciones(entrada.elecciones(), aparicionesPorGusto, errores);

        if (!errores.isEmpty()) {
            throw new ErrorDeDatosInvalidos(errores);
        }
        return new PerfilValidado(
                carrera, semestre, fechaNacimiento, sector, habilidades, clases, elecciones);
    }

    private static String leerCarrera(
            String carrera, Set<String> carrerasValidas, List<CampoInvalido> errores) {
        String limpia = carrera == null ? "" : carrera.trim();
        if (!carrerasValidas.contains(limpia)) {
            errores.add(new CampoInvalido("carrera", "Elige tu carrera."));
        }
        return limpia;
    }

    private static Integer leerSemestre(Integer semestre, List<CampoInvalido> errores) {
        if (semestre == null || semestre < 1 || semestre > 10) {
            errores.add(new CampoInvalido("semestre", "El semestre va del 1 al 10."));
            return null;
        }
        return semestre;
    }

    private static LocalDate leerFechaDeNacimiento(
            String fecha, LocalDate hoy, List<CampoInvalido> errores) {
        String limpia = fecha == null ? "" : fecha.trim();
        if (!FECHA.matcher(limpia).matches()) {
            errores.add(new CampoInvalido("fechaNacimiento", "Escribe tu fecha de nacimiento."));
            return null;
        }
        LocalDate leida;
        try {
            leida = LocalDate.parse(limpia);
        } catch (DateTimeParseException error) {
            errores.add(new CampoInvalido("fechaNacimiento", "Escribe tu fecha de nacimiento."));
            return null;
        }
        if (leida.isAfter(hoy)) {
            errores.add(new CampoInvalido("fechaNacimiento", "La fecha no puede ser futura."));
            return null;
        }
        if (leida.isBefore(PRIMERA_FECHA)) {
            errores.add(new CampoInvalido("fechaNacimiento", "La fecha de nacimiento no es válida."));
            return null;
        }
        return leida;
    }

    private static List<String> leerHabilidades(
            List<String> habilidades, List<CampoInvalido> errores) {
        if (habilidades == null || habilidades.size() < MINIMO_DE_HABILIDADES) {
            errores.add(new CampoInvalido("habilidades", "Elige al menos 2 habilidades."));
            return List.of();
        }
        if (habilidades.size() > MAXIMO_DE_HABILIDADES) {
            errores.add(new CampoInvalido("habilidades", "Puedes elegir hasta 15 habilidades."));
            return List.of();
        }
        List<String> limpias = new ArrayList<>();
        Set<String> vistas = new HashSet<>();
        boolean formatoInvalido = false;
        boolean repetida = false;
        boolean caracterInvalido = false;
        for (String habilidad : habilidades) {
            String limpia = habilidad == null ? "" : habilidad.trim();
            if (TextoInvalido.contieneCaracterNulo(limpia)) {
                caracterInvalido = true;
                continue;
            }
            if (limpia.length() < 2 || limpia.length() > LONGITUD_MAXIMA_HABILIDAD) {
                formatoInvalido = true;
                continue;
            }
            if (!vistas.add(limpia.toLowerCase(Locale.ROOT))) {
                repetida = true;
            }
            limpias.add(limpia);
        }
        if (caracterInvalido) {
            errores.add(new CampoInvalido("habilidades", TextoInvalido.MENSAJE));
        } else {
            if (formatoInvalido) {
                errores.add(new CampoInvalido("habilidades", "Cada habilidad lleva de 2 a 24 letras."));
            }
            if (repetida) {
                errores.add(new CampoInvalido("habilidades", "No repitas habilidades."));
            }
        }
        return limpias;
    }

    private static String leerSector(
            String sector, Set<String> barriosValidos, List<CampoInvalido> errores) {
        if (sector == null || sector.isBlank()) {
            return null;
        }
        String limpio = sector.trim();
        if (!barriosValidos.contains(limpio)) {
            errores.add(new CampoInvalido("sector", "Elige un sector de la lista."));
            return null;
        }
        return limpio;
    }

    private static List<ClaseDelEstudiante> leerClases(
            List<Clase> clases, List<CampoInvalido> errores) {
        if (clases == null) {
            errores.add(new CampoInvalido("clases", "Envía tu horario de clases."));
            return List.of();
        }
        if (clases.size() > MAXIMO_DE_CLASES) {
            errores.add(new CampoInvalido("clases", "Puedes registrar hasta 40 clases."));
            return List.of();
        }
        List<ClaseDelEstudiante> limpias = new ArrayList<>();
        for (Clase clase : clases) {
            ClaseDelEstudiante validada = leerClase(clase, errores);
            if (validada == null) {
                return List.of();
            }
            limpias.add(validada);
        }
        for (int i = 0; i < limpias.size(); i++) {
            for (int j = i + 1; j < limpias.size(); j++) {
                ClaseDelEstudiante una = limpias.get(i);
                ClaseDelEstudiante otra = limpias.get(j);
                if (seCruzan(una, otra)) {
                    errores.add(new CampoInvalido("clases", "El " + DIAS.get(una.dia()) + ", "
                            + describir(una) + " se cruza con " + describir(otra) + "."));
                    return List.of();
                }
            }
        }
        return limpias;
    }

    private static ClaseDelEstudiante leerClase(Clase clase, List<CampoInvalido> errores) {
        if (clase == null) {
            errores.add(new CampoInvalido("clases", "Revisa tus clases."));
            return null;
        }
        String dia = clase.dia() == null ? "" : clase.dia().trim();
        if (!DIAS.containsKey(dia)) {
            errores.add(new CampoInvalido("clases", "Elige un día de la semana válido."));
            return null;
        }
        String desdeTexto = clase.desde() == null ? "" : clase.desde().trim();
        String hastaTexto = clase.hasta() == null ? "" : clase.hasta().trim();
        if (!HORA.matcher(desdeTexto).matches() || !HORA.matcher(hastaTexto).matches()) {
            errores.add(new CampoInvalido("clases", "Usa horas en punto o y media."));
            return null;
        }
        LocalTime desde = LocalTime.parse(desdeTexto);
        LocalTime hasta = LocalTime.parse(hastaTexto);
        String materia = clase.materia() == null ? null : clase.materia().trim();
        if (materia != null && materia.isEmpty()) {
            materia = null;
        }
        if (materia != null && TextoInvalido.contieneCaracterNulo(materia)) {
            errores.add(new CampoInvalido("clases", TextoInvalido.MENSAJE));
            return null;
        }
        if (materia != null && materia.length() > LONGITUD_MAXIMA_MATERIA) {
            errores.add(new CampoInvalido("clases", "El nombre de la materia admite hasta 60 letras."));
            return null;
        }
        if (!desde.isBefore(hasta)) {
            errores.add(new CampoInvalido("clases", "El " + DIAS.get(dia) + ", "
                    + describir(desdeTexto, hastaTexto, materia) + " debe empezar antes de terminar."));
            return null;
        }
        return new ClaseDelEstudiante(dia, desde, hasta, materia);
    }

    private static boolean seCruzan(ClaseDelEstudiante una, ClaseDelEstudiante otra) {
        return una.dia().equals(otra.dia())
                && una.desde().isBefore(otra.hasta())
                && una.hasta().isAfter(otra.desde());
    }

    private static String describir(ClaseDelEstudiante clase) {
        return describir(
                clase.desde().toString(), clase.hasta().toString(), clase.materia());
    }

    private static String describir(String desde, String hasta, String materia) {
        if (materia != null && !materia.isBlank()) {
            return materia;
        }
        return "la clase de " + desde + " a " + hasta;
    }

    private static List<String> leerElecciones(
            List<String> elecciones,
            Map<String, Integer> aparicionesPorGusto,
            List<CampoInvalido> errores) {
        if (elecciones == null || elecciones.size() != RONDAS_DEL_JUEGO) {
            errores.add(new CampoInvalido(
                    "elecciones", "Elige una carta en cada una de las 6 rondas."));
            return List.of();
        }
        List<String> limpias = new ArrayList<>();
        Map<String, Integer> vecesElegido = new HashMap<>();
        for (String eleccion : elecciones) {
            String limpia = eleccion == null ? "" : eleccion.trim();
            Integer apariciones = aparicionesPorGusto.get(limpia);
            if (apariciones == null) {
                errores.add(new CampoInvalido(
                        "elecciones", "Elige una carta en cada una de las 6 rondas."));
                return List.of();
            }
            int veces = vecesElegido.merge(limpia, 1, Integer::sum);
            if (veces > apariciones) {
                errores.add(new CampoInvalido(
                        "elecciones",
                        "No puedes elegir un gusto más veces de las que aparece en el juego."));
                return List.of();
            }
            limpias.add(limpia);
        }
        return limpias;
    }
}
