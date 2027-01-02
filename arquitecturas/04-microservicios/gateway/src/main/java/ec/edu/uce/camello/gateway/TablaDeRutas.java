package ec.edu.uce.camello.gateway;

import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/** Dice qué servicio atiende cada ruta del contrato. Lo que no está aquí no se publica. */
public final class TablaDeRutas {

    private static final Map<String, Servicio> POR_PRIMERA_PARTE = Map.ofEntries(
            Map.entry("catalogos", Servicio.CUENTAS),
            Map.entry("cuentas", Servicio.CUENTAS),
            Map.entry("codigos", Servicio.CUENTAS),
            Map.entry("sesiones", Servicio.CUENTAS),
            Map.entry("estudiantes", Servicio.CUENTAS),
            Map.entry("negocios", Servicio.CUENTAS),
            Map.entry("fotos", Servicio.CUENTAS),
            Map.entry("ofertas", Servicio.OFERTAS),
            Map.entry("recomendaciones", Servicio.EMPAREJAMIENTO),
            Map.entry("guardados", Servicio.EMPAREJAMIENTO),
            Map.entry("postulaciones", Servicio.POSTULACIONES),
            Map.entry("trabajos", Servicio.POSTULACIONES),
            Map.entry("calificaciones", Servicio.POSTULACIONES));

    private static final String FOTOS_DE_OFERTAS = "/fotos/ofertas/";

    /** Sin esto, `/catalogos/../interno/...` llegaría a una ruta interna del servicio. */
    private static final Pattern RUTA_LIMPIA = Pattern.compile("(/(?!\\.{1,2}(/|$))[A-Za-z0-9._-]+)+");

    private TablaDeRutas() {
    }

    public static Optional<Servicio> buscar(String ruta) {
        if (!RUTA_LIMPIA.matcher(ruta).matches()) {
            return Optional.empty();
        }
        if (ruta.startsWith(FOTOS_DE_OFERTAS)) {
            return Optional.of(Servicio.OFERTAS);
        }
        return Optional.ofNullable(POR_PRIMERA_PARTE.get(ruta.split("/")[1]));
    }
}
