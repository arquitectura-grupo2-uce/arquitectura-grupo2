package ec.edu.uce.camello.cuentas.dominio;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;

import ec.edu.uce.camello.dominio.cuentas.Rol;
import ec.edu.uce.camello.dominio.errores.CampoInvalido;
import ec.edu.uce.camello.dominio.errores.ErrorDeDatosInvalidos;
import ec.edu.uce.camello.dominio.errores.TextoInvalido;

/** Reglas de registro, ingreso y datos de una cuenta. Sin Spring ni base de datos. */
public final class ReglasDeCuenta {

    public static final int LONGITUD_MINIMA_NOMBRE = 2;
    public static final int LONGITUD_MAXIMA_NOMBRE = 80;
    public static final int LONGITUD_MAXIMA_CORREO = 120;
    public static final long PESO_MAXIMO_FOTO = 5L * 1024 * 1024;
    public static final String DOMINIO_ESTUDIANTE = "@uce.edu.ec";

    private static final Pattern FORMATO_DE_CORREO = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Set<String> TIPOS_DE_FOTO = Set.of("image/jpeg", "image/png");

    private ReglasDeCuenta() {
    }

    public record CuentaValidada(Rol rol, String nombre, String correo, String extensionDeFoto) {
    }

    public record IngresoValidado(String correo, String codigo) {
    }

    public static CuentaValidada validarRegistro(
            String rol, String nombre, String correo, String aceptaTerminos,
            boolean llegaFoto, String tipoDeFoto, long pesoDeFoto, byte[] contenidoDeFoto) {
        List<CampoInvalido> errores = new ArrayList<>();

        Rol rolValido = interpretarRol(rol);
        if (rolValido == null) {
            errores.add(new CampoInvalido("rol", "Elige si eres estudiante o empleador."));
        }

        String nombreLimpio = nombre == null ? "" : nombre.trim();
        if (TextoInvalido.contieneCaracterNulo(nombreLimpio)) {
            errores.add(new CampoInvalido("nombre", TextoInvalido.MENSAJE));
        } else if (nombreLimpio.length() < LONGITUD_MINIMA_NOMBRE) {
            errores.add(new CampoInvalido("nombre", "Escribe tu nombre y apellido."));
        } else if (nombreLimpio.length() > LONGITUD_MAXIMA_NOMBRE) {
            errores.add(new CampoInvalido("nombre", "El nombre admite hasta 80 letras."));
        }

        String correoLimpio = correo == null ? "" : correo.trim().toLowerCase(Locale.ROOT);
        String problemaDeCorreo = problemaDeCorreo(correoLimpio, rolValido);
        if (problemaDeCorreo != null) {
            errores.add(new CampoInvalido("correo", problemaDeCorreo));
        }

        if (!aceptaTerminos(aceptaTerminos)) {
            errores.add(new CampoInvalido("aceptaTerminos", "Acepta los términos para continuar."));
        }

        String extensionDeFoto =
                validarFoto(llegaFoto, tipoDeFoto, pesoDeFoto, contenidoDeFoto, errores);

        if (!errores.isEmpty()) {
            throw new ErrorDeDatosInvalidos(errores);
        }
        return new CuentaValidada(rolValido, nombreLimpio, correoLimpio, extensionDeFoto);
    }

    public static String validarCorreo(String correo) {
        String limpio = correo == null ? "" : correo.trim().toLowerCase(Locale.ROOT);
        String problema = problemaDeCorreo(limpio, null);
        if (problema != null) {
            throw new ErrorDeDatosInvalidos(List.of(new CampoInvalido("correo", problema)));
        }
        return limpio;
    }

    public static IngresoValidado validarIngreso(String correo, String codigo) {
        List<CampoInvalido> errores = new ArrayList<>();
        String correoLimpio = "";
        try {
            correoLimpio = validarCorreo(correo);
        } catch (ErrorDeDatosInvalidos error) {
            errores.addAll(error.campos());
        }

        String codigoLimpio = codigo == null ? "" : codigo.trim();
        if (!ReglasDeCodigo.tieneFormatoValido(codigoLimpio)) {
            errores.add(new CampoInvalido("codigo", "Escribe los 4 números del código."));
        }

        if (!errores.isEmpty()) {
            throw new ErrorDeDatosInvalidos(errores);
        }
        return new IngresoValidado(correoLimpio, codigoLimpio);
    }

    public static String validarRenovacion(String tokenDeRenovacion) {
        if (tokenDeRenovacion == null || tokenDeRenovacion.isBlank()) {
            throw new ErrorDeDatosInvalidos(List.of(
                    new CampoInvalido("tokenDeRenovacion", "Envía el token de renovación.")));
        }
        return tokenDeRenovacion.trim();
    }

    private static Rol interpretarRol(String rol) {
        if (rol == null) {
            return null;
        }
        try {
            return Rol.valueOf(rol.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException error) {
            return null;
        }
    }

    private static boolean aceptaTerminos(String aceptaTerminos) {
        return aceptaTerminos != null && "true".equalsIgnoreCase(aceptaTerminos.trim());
    }

    private static String problemaDeCorreo(String correoLimpio, Rol rol) {
        if (correoLimpio.isEmpty()) {
            return "Escribe tu correo.";
        }
        if (TextoInvalido.contieneCaracterNulo(correoLimpio)) {
            return "Revisa tu correo.";
        }
        if (correoLimpio.length() > LONGITUD_MAXIMA_CORREO
                || !FORMATO_DE_CORREO.matcher(correoLimpio).matches()) {
            return "Revisa tu correo.";
        }
        if (rol == Rol.ESTUDIANTE && !correoLimpio.endsWith(DOMINIO_ESTUDIANTE)) {
            return "Usa tu correo @uce.edu.ec";
        }
        return null;
    }

    private static String validarFoto(
            boolean llegaFoto, String tipoDeFoto, long pesoDeFoto,
            byte[] contenidoDeFoto, List<CampoInvalido> errores) {
        if (!llegaFoto || pesoDeFoto <= 0
                || contenidoDeFoto == null || contenidoDeFoto.length == 0) {
            errores.add(new CampoInvalido("foto", "Sube una foto tuya."));
            return null;
        }
        String tipo = tipoDeFoto == null
                ? ""
                : tipoDeFoto.split(";", 2)[0].trim().toLowerCase(Locale.ROOT);
        if (!TIPOS_DE_FOTO.contains(tipo)) {
            errores.add(new CampoInvalido("foto", "La foto debe ser JPG o PNG."));
            return null;
        }
        if (pesoDeFoto > PESO_MAXIMO_FOTO) {
            errores.add(new CampoInvalido("foto", "La foto pesa más de 5 MB."));
            return null;
        }
        // El tipo declarado por el navegador no basta: la extensión sale del contenido real.
        String extension = extensionDeImagenValida(contenidoDeFoto);
        if (extension == null) {
            errores.add(new CampoInvalido("foto", "La foto debe ser JPG o PNG."));
        }
        return extension;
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
