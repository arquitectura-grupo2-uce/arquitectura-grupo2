package ec.edu.uce.camello.ofertas;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;

import ec.edu.uce.camello.dominio.errores.CampoInvalido;
import ec.edu.uce.camello.dominio.errores.ErrorDeDatosInvalidos;
import ec.edu.uce.camello.dominio.errores.TextoInvalido;
import ec.edu.uce.camello.dominio.ofertas.Turno;

/** Reglas de una oferta y de su foto. Sin Spring ni base de datos. */
public final class ReglasDeOferta {

    public static final int LONGITUD_MINIMA_TITULO = 5;
    public static final int LONGITUD_MAXIMA_TITULO = 80;
    public static final int LONGITUD_MINIMA_DESCRIPCION = 10;
    public static final int LONGITUD_MAXIMA_DESCRIPCION = 500;
    public static final int MAXIMO_DE_TAREAS = 6;
    public static final int LONGITUD_MAXIMA_TAREA = 120;
    public static final int MAXIMO_DE_HABILIDADES = 5;
    public static final int LONGITUD_MAXIMA_HABILIDAD = 24;
    public static final BigDecimal PAGO_MINIMO = new BigDecimal("1");
    public static final BigDecimal PAGO_MAXIMO = new BigDecimal("500");
    public static final long PESO_MAXIMO_FOTO = 5L * 1024 * 1024;

    public static final List<String> DIAS = List.of(
            "LUNES", "MARTES", "MIERCOLES", "JUEVES", "VIERNES", "SABADO", "DOMINGO");
    public static final List<String> FORMAS_DE_PAGO = List.of("TRANSFERENCIA", "EFECTIVO");

    private static final Pattern HORA = Pattern.compile("^([01]\\d|2[0-3]):(00|30)$");
    private static final Set<String> TIPOS_DE_FOTO = Set.of("image/jpeg", "image/png");

    private ReglasDeOferta() {
    }

    public record OfertaValidada(
            String titulo,
            String descripcion,
            List<String> tareas,
            String categoria,
            List<String> habilidades,
            Turno turno,
            BigDecimal pagoPorDia,
            String formaDePago) {

        public OfertaValidada {
            tareas = List.copyOf(tareas);
            habilidades = List.copyOf(habilidades);
        }
    }

    public static OfertaValidada validar(
            OfertaNueva datos, Set<String> categoriasValidas, LocalDate hoy) {
        OfertaNueva entrada = datos == null
                ? new OfertaNueva(null, null, null, null, null, null, null, null)
                : datos;
        List<CampoInvalido> errores = new ArrayList<>();

        String titulo = leerTitulo(entrada.titulo(), errores);
        String descripcion = leerDescripcion(entrada.descripcion(), errores);
        List<String> tareas = leerTareas(entrada.tareas(), errores);
        String categoria = leerCategoria(entrada.categoria(), categoriasValidas, errores);
        List<String> habilidades = leerHabilidades(entrada.habilidades(), errores);
        Turno turno = leerTurno(entrada.turno(), hoy, errores);
        BigDecimal pagoPorDia = leerPago(entrada.pagoPorDia(), errores);
        String formaDePago = leerFormaDePago(entrada.formaDePago(), errores);

        if (!errores.isEmpty()) {
            throw new ErrorDeDatosInvalidos(errores);
        }
        return new OfertaValidada(
                titulo, descripcion, tareas, categoria, habilidades, turno, pagoPorDia, formaDePago);
    }

    /**
     * Comprueba el tipo declarado, el peso y el contenido real de la foto.
     * Devuelve la extensión que corresponde al contenido, no al nombre del archivo.
     */
    public static String validarFoto(String tipoContenido, long pesoEnBytes, byte[] contenido) {
        if (contenido == null || contenido.length == 0 || pesoEnBytes <= 0) {
            throw new ErrorDeDatosInvalidos(List.of(
                    new CampoInvalido("foto", "Sube una foto de la oferta.")));
        }
        String tipo = tipoContenido == null
                ? ""
                : tipoContenido.split(";", 2)[0].trim().toLowerCase(Locale.ROOT);
        if (!TIPOS_DE_FOTO.contains(tipo)) {
            throw new ErrorDeDatosInvalidos(List.of(
                    new CampoInvalido("foto", "La foto debe ser JPG o PNG.")));
        }
        if (pesoEnBytes > PESO_MAXIMO_FOTO) {
            throw new ErrorDeDatosInvalidos(List.of(
                    new CampoInvalido("foto", "La foto pesa más de 5 MB.")));
        }
        String extension = extensionDeImagenValida(contenido);
        if (extension == null) {
            throw new ErrorDeDatosInvalidos(List.of(
                    new CampoInvalido("foto", "La foto debe ser JPG o PNG.")));
        }
        return extension;
    }

    private static String leerTitulo(String titulo, List<CampoInvalido> errores) {
        String limpio = limpiar(titulo);
        if (TextoInvalido.contieneCaracterNulo(limpio)) {
            errores.add(new CampoInvalido("titulo", TextoInvalido.MENSAJE));
        } else if (limpio.length() < LONGITUD_MINIMA_TITULO) {
            errores.add(new CampoInvalido(
                    "titulo", "El título lleva al menos 5 caracteres."));
        } else if (limpio.length() > LONGITUD_MAXIMA_TITULO) {
            errores.add(new CampoInvalido(
                    "titulo", "El título admite hasta 80 caracteres."));
        }
        return limpio;
    }

    private static String leerDescripcion(String descripcion, List<CampoInvalido> errores) {
        String limpia = limpiar(descripcion);
        if (TextoInvalido.contieneCaracterNulo(limpia)) {
            errores.add(new CampoInvalido("descripcion", TextoInvalido.MENSAJE));
        } else if (limpia.length() < LONGITUD_MINIMA_DESCRIPCION) {
            errores.add(new CampoInvalido(
                    "descripcion", "La descripción lleva al menos 10 caracteres."));
        } else if (limpia.length() > LONGITUD_MAXIMA_DESCRIPCION) {
            errores.add(new CampoInvalido(
                    "descripcion", "La descripción admite hasta 500 caracteres."));
        }
        return limpia;
    }

    private static List<String> leerTareas(List<String> tareas, List<CampoInvalido> errores) {
        if (tareas == null) {
            return List.of();
        }
        if (tareas.size() > MAXIMO_DE_TAREAS) {
            errores.add(new CampoInvalido("tareas", "Puedes agregar hasta 6 tareas."));
            return List.of();
        }
        List<String> limpias = new ArrayList<>();
        boolean formatoInvalido = false;
        boolean caracterInvalido = false;
        for (String tarea : tareas) {
            String limpia = limpiar(tarea);
            if (TextoInvalido.contieneCaracterNulo(limpia)) {
                caracterInvalido = true;
                continue;
            }
            if (limpia.isEmpty() || limpia.length() > LONGITUD_MAXIMA_TAREA) {
                formatoInvalido = true;
                continue;
            }
            limpias.add(limpia);
        }
        if (caracterInvalido) {
            errores.add(new CampoInvalido("tareas", TextoInvalido.MENSAJE));
        } else if (formatoInvalido) {
            errores.add(new CampoInvalido("tareas", "Cada tarea lleva de 1 a 120 caracteres."));
        }
        return limpias;
    }

    private static String leerCategoria(
            String categoria, Set<String> categoriasValidas, List<CampoInvalido> errores) {
        String limpia = limpiar(categoria);
        if (!categoriasValidas.contains(limpia)) {
            errores.add(new CampoInvalido("categoria", "Elige una categoría de la lista."));
        }
        return limpia;
    }

    private static List<String> leerHabilidades(
            List<String> habilidades, List<CampoInvalido> errores) {
        if (habilidades == null || habilidades.isEmpty()) {
            errores.add(new CampoInvalido("habilidades", "Agrega al menos una habilidad."));
            return List.of();
        }
        if (habilidades.size() > MAXIMO_DE_HABILIDADES) {
            errores.add(new CampoInvalido("habilidades", "Puedes agregar hasta 5 habilidades."));
            return List.of();
        }
        List<String> limpias = new ArrayList<>();
        Set<String> vistas = new HashSet<>();
        boolean formatoInvalido = false;
        boolean repetida = false;
        boolean caracterInvalido = false;
        for (String habilidad : habilidades) {
            String limpia = limpiar(habilidad);
            if (TextoInvalido.contieneCaracterNulo(limpia)) {
                caracterInvalido = true;
                continue;
            }
            if (limpia.isEmpty() || limpia.length() > LONGITUD_MAXIMA_HABILIDAD) {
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
            errores.add(new CampoInvalido("habilidades", TextoInvalido.MENSAJE));
        } else {
            if (formatoInvalido) {
                errores.add(new CampoInvalido(
                        "habilidades", "Cada habilidad lleva de 1 a 24 caracteres."));
            }
            if (repetida) {
                errores.add(new CampoInvalido("habilidades", "No repitas habilidades."));
            }
        }
        return limpias;
    }

    private static Turno leerTurno(TurnoNuevo turno, LocalDate hoy, List<CampoInvalido> errores) {
        if (turno == null) {
            errores.add(new CampoInvalido("turno", "Indica el turno del trabajo."));
            return null;
        }
        String tipo = limpiar(turno.tipo());
        boolean semanal = "SEMANAL".equals(tipo);
        boolean unico = "UNICO".equals(tipo);
        if (!semanal && !unico) {
            errores.add(new CampoInvalido(
                    "turno.tipo", "Elige si el turno es semanal o de un solo día."));
        }

        String dia = null;
        if (semanal) {
            dia = limpiar(turno.dia());
            if (!DIAS.contains(dia)) {
                errores.add(new CampoInvalido("turno.dia", "Elige el día de la semana."));
                dia = null;
            }
        }

        LocalDate fecha = null;
        if (unico) {
            fecha = leerFecha(turno.fecha(), hoy, errores);
        }

        LocalTime desde = leerHora(
                turno.desde(), "turno.desde", "Indica la hora de inicio.", errores);
        LocalTime hasta = leerHora(
                turno.hasta(), "turno.hasta", "Indica la hora de fin.", errores);
        if (desde != null && hasta != null && !desde.isBefore(hasta)) {
            errores.add(new CampoInvalido(
                    "turno.hasta", "La hora de fin debe ser después de la de inicio."));
        }

        if ((!semanal && !unico) || desde == null || hasta == null
                || (semanal && dia == null) || (unico && fecha == null)) {
            return null;
        }
        return new Turno(tipo, dia, fecha, desde, hasta);
    }

    private static LocalDate leerFecha(
            String fecha, LocalDate hoy, List<CampoInvalido> errores) {
        String limpia = limpiar(fecha);
        if (limpia.isEmpty()) {
            errores.add(new CampoInvalido("turno.fecha", "Elige la fecha del trabajo."));
            return null;
        }
        try {
            LocalDate valor = LocalDate.parse(limpia);
            if (valor.isBefore(hoy)) {
                errores.add(new CampoInvalido(
                        "turno.fecha", "Elige una fecha de hoy en adelante."));
                return null;
            }
            return valor;
        } catch (DateTimeParseException error) {
            errores.add(new CampoInvalido(
                    "turno.fecha", "Usa una fecha válida (AAAA-MM-DD)."));
            return null;
        }
    }

    private static LocalTime leerHora(
            String hora, String campo, String mensajeSiFalta, List<CampoInvalido> errores) {
        String limpia = limpiar(hora);
        if (limpia.isEmpty()) {
            errores.add(new CampoInvalido(campo, mensajeSiFalta));
            return null;
        }
        if (!HORA.matcher(limpia).matches()) {
            errores.add(new CampoInvalido(campo, "Usa horas en punto o y media (HH:mm)."));
            return null;
        }
        return LocalTime.parse(limpia);
    }

    private static BigDecimal leerPago(BigDecimal pago, List<CampoInvalido> errores) {
        if (pago == null) {
            errores.add(new CampoInvalido("pagoPorDia", "Escribe el pago por día."));
            return null;
        }
        if (pago.scale() > 2) {
            errores.add(new CampoInvalido(
                    "pagoPorDia", "Usa un monto válido con hasta dos decimales."));
            return null;
        }
        if (pago.compareTo(PAGO_MINIMO) < 0 || pago.compareTo(PAGO_MAXIMO) > 0) {
            errores.add(new CampoInvalido(
                    "pagoPorDia", "El pago por día debe estar entre $1 y $500."));
            return null;
        }
        return pago;
    }

    private static String leerFormaDePago(
            String formaDePago, List<CampoInvalido> errores) {
        String limpia = limpiar(formaDePago);
        if (!FORMAS_DE_PAGO.contains(limpia)) {
            errores.add(new CampoInvalido("formaDePago", "Elige la forma de pago."));
        }
        return limpia;
    }

    private static String limpiar(String texto) {
        return texto == null ? "" : texto.trim();
    }

    private static String extensionDeImagenValida(byte[] contenido) {
        try (ImageInputStream entrada =
                new MemoryCacheImageInputStream(new ByteArrayInputStream(contenido))) {
            Iterator<ImageReader> lectores = ImageIO.getImageReaders(entrada);
            if (!lectores.hasNext()) {
                return null;
            }
            ImageReader lector = lectores.next();
            try {
                lector.setInput(entrada, false, true);
                String formato = lector.getFormatName().toLowerCase(Locale.ROOT);
                if (lector.getWidth(0) <= 0 || lector.getHeight(0) <= 0) {
                    return null;
                }
                if ("png".equals(formato)) {
                    return "png";
                }
                if ("jpeg".equals(formato) || "jpg".equals(formato)) {
                    return "jpg";
                }
                return null;
            } finally {
                lector.dispose();
            }
        } catch (IOException | RuntimeException error) {
            return null;
        }
    }
}
