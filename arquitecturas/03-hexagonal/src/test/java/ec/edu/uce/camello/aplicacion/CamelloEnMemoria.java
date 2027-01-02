package ec.edu.uce.camello.aplicacion;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import ec.edu.uce.camello.adaptador.salida.memoria.CalificacionRepositorioEnMemoria;
import ec.edu.uce.camello.adaptador.salida.memoria.CuentasEnMemoria;
import ec.edu.uce.camello.adaptador.salida.memoria.ExperienciaRepositorioEnMemoria;
import ec.edu.uce.camello.adaptador.salida.memoria.GuardadosRepositorioEnMemoria;
import ec.edu.uce.camello.adaptador.salida.memoria.NotaRepositorioEnMemoria;
import ec.edu.uce.camello.adaptador.salida.memoria.OcupacionRepositorioEnMemoria;
import ec.edu.uce.camello.adaptador.salida.memoria.OfertasEnMemoria;
import ec.edu.uce.camello.adaptador.salida.memoria.PostulacionRepositorioEnMemoria;
import ec.edu.uce.camello.adaptador.salida.memoria.TrabajoRepositorioEnMemoria;
import ec.edu.uce.camello.adaptador.salida.memoria.TransaccionEnMemoria;
import ec.edu.uce.camello.aplicacion.emparejamiento.EmparejamientoServicio;
import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.entrada.ConsultarRecomendaciones;
import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.entrada.GuardarOfertas;
import ec.edu.uce.camello.aplicacion.postulaciones.CalificacionServicio;
import ec.edu.uce.camello.aplicacion.postulaciones.PostulacionServicio;
import ec.edu.uce.camello.aplicacion.postulaciones.TrabajoServicio;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.entrada.Calificar;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.entrada.ConsultarNotas;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.entrada.ConsultarPostulaciones;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.entrada.DecidirPostulacion;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.entrada.GestionarTrabajos;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.entrada.Postular;
import ec.edu.uce.camello.dominio.catalogos.Catalogos;
import ec.edu.uce.camello.dominio.cuentas.ClaseDelEstudiante;
import ec.edu.uce.camello.dominio.cuentas.DatosDelPostulante;
import ec.edu.uce.camello.dominio.cuentas.PerfilDelEstudiante;
import ec.edu.uce.camello.dominio.ofertas.Oferta;
import ec.edu.uce.camello.dominio.ofertas.Turno;

/**
 * Arma los casos de uso reales con los adaptadores en memoria. Hace lo mismo que el paquete
 * {@code configuracion}, pero sin Spring ni base de datos. Las pruebas solo ven puertos de entrada.
 */
public class CamelloEnMemoria {

    public static final long DANI = 1;
    public static final long LIBRERIA = 2;
    public static final Instant AHORA = Instant.parse("2027-01-04T15:00:00Z");

    private final OfertasEnMemoria ofertas = new OfertasEnMemoria();

    public final Postular postular;
    public final ConsultarPostulaciones postulaciones;
    public final DecidirPostulacion decidir;
    public final GestionarTrabajos trabajos;
    public final Calificar calificar;
    public final ConsultarNotas notas;
    public final ConsultarRecomendaciones recomendaciones;
    public final GuardarOfertas guardar;

    public CamelloEnMemoria() {
        Clock reloj = Clock.fixed(AHORA, ZoneOffset.UTC);
        var cuentas = new CuentasEnMemoria();
        var ocupaciones = new OcupacionRepositorioEnMemoria();
        var postulacionesGuardadas = new PostulacionRepositorioEnMemoria(reloj);
        var trabajosGuardados = new TrabajoRepositorioEnMemoria(postulacionesGuardadas, ocupaciones);
        var calificaciones = new CalificacionRepositorioEnMemoria(trabajosGuardados);
        var notasGuardadas = new NotaRepositorioEnMemoria(trabajosGuardados, calificaciones);
        var transaccion = new TransaccionEnMemoria();

        var emparejamiento = new EmparejamientoServicio(
                ofertas, cuentas, CamelloEnMemoria::catalogos, ocupaciones,
                new ExperienciaRepositorioEnMemoria(), new GuardadosRepositorioEnMemoria());
        var postulacion = new PostulacionServicio(
                postulacionesGuardadas, trabajosGuardados, notasGuardadas, ofertas,
                emparejamiento, emparejamiento, cuentas, transaccion);
        var calificacion = new CalificacionServicio(
                calificaciones, trabajosGuardados, notasGuardadas, ofertas, cuentas, transaccion, reloj);

        postular = postulacion;
        postulaciones = postulacion;
        decidir = postulacion;
        trabajos = new TrabajoServicio(
                trabajosGuardados, calificaciones, ofertas, emparejamiento, cuentas, transaccion, reloj);
        calificar = calificacion;
        notas = calificacion;
        recomendaciones = emparejamiento;
        guardar = emparejamiento;

        cuentas.agregarNegocio(LIBRERIA, "Calle de Prueba N12-34");
        cuentas.agregarEstudiante(
                new DatosDelPostulante(
                        DANI, "Dani Paredes", "Sistemas de Información", 7, "/fotos/dani.png", HABILIDADES),
                new PerfilDelEstudiante(
                        "Sistemas de Información", "La Gasca", HABILIDADES,
                        List.of(new ClaseDelEstudiante(
                                "LUNES", LocalTime.of(7, 0), LocalTime.of(9, 0), "Programación Web")),
                        Map.of("ARREGLAR", 3)));
    }

    /** Publica un turno semanal de soporte técnico en La Gasca, a nombre de la librería. */
    public void publicar(long ofertaId, String titulo, String dia, int desde, int hasta) {
        ofertas.publicar(new Oferta(
                ofertaId, Oferta.PUBLICADA, LIBRERIA, "Librería El Estudiante", "La Gasca", titulo,
                "Revisar las computadoras.", List.of(), "SOPORTE_TECNICO", List.of("Computadoras"),
                new Turno("SEMANAL", dia, null, LocalTime.of(desde, 0), LocalTime.of(hasta, 0)),
                BigDecimal.valueOf(15), BigDecimal.valueOf(60), "EFECTIVO", null, AHORA));
    }

    private static final List<String> HABILIDADES = List.of("Computadoras", "Excel");

    private static Catalogos catalogos() {
        return new Catalogos(
                List.of(new Catalogos.Carrera("Sistemas de Información", HABILIDADES)),
                List.of(new Catalogos.Categoria("SOPORTE_TECNICO", "Soporte técnico", "ARREGLAR")),
                List.of(new Catalogos.Barrio("La Gasca", -0.192, -78.501, 0.8)),
                List.of("Librería"),
                List.of(new Catalogos.Gusto("ARREGLAR", 3)));
    }
}
