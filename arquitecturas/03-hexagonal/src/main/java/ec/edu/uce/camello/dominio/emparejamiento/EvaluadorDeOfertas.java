package ec.edu.uce.camello.dominio.emparejamiento;

import static java.util.stream.Collectors.toMap;

import java.util.Map;
import java.util.Set;

import ec.edu.uce.camello.dominio.catalogos.Catalogos;
import ec.edu.uce.camello.dominio.ofertas.Oferta;
import ec.edu.uce.camello.dominio.ofertas.Turno;

/** Compara las ofertas con un solo estudiante: su semana, su afinidad y su casa. */
public class EvaluadorDeOfertas {

    private final CalculadoraDeAfinidad calculadora = new CalculadoraDeAfinidad();
    private final Semana semana;
    private final PerfilParaAfinidad perfil;
    private final String sector;
    private final Set<Long> guardadas;
    private final Map<String, Catalogos.Barrio> barrios;
    private final Map<String, String> gustoPorCategoria;
    private final Map<String, Integer> aparicionesPorGusto;

    public EvaluadorDeOfertas(
            Semana semana, PerfilParaAfinidad perfil, String sector, Set<Long> guardadas, Catalogos catalogos) {
        this.semana = semana;
        this.perfil = perfil;
        this.sector = sector;
        this.guardadas = guardadas;
        this.barrios = catalogos.barrios().stream()
                .collect(toMap(Catalogos.Barrio::nombre, barrio -> barrio));
        this.gustoPorCategoria = catalogos.categorias().stream()
                .collect(toMap(Catalogos.Categoria::codigo, Catalogos.Categoria::gusto));
        this.aparicionesPorGusto = catalogos.gustos().stream()
                .collect(toMap(Catalogos.Gusto::codigo, Catalogos.Gusto::aparicionesEnElJuego));
    }

    public Recomendacion evaluar(Oferta oferta) {
        return new Recomendacion(
                oferta,
                buscarChoque(oferta.turno()),
                calcularAfinidad(oferta),
                quedaCercaDeCasa(oferta.barrio()),
                guardadas.contains(oferta.id()));
    }

    private Choque buscarChoque(Turno turno) {
        return semana.primerChoqueCon(bloqueDe(turno))
                .map(ocupacion -> new Choque(ocupacion.tipo(), ocupacion.nombre()))
                .orElse(null);
    }

    private Afinidad calcularAfinidad(Oferta oferta) {
        String gusto = gustoPorCategoria.get(oferta.categoria());
        return calculadora.calcular(perfil, new OfertaParaAfinidad(
                Set.copyOf(oferta.habilidades()),
                oferta.categoria(),
                barrios.get(oferta.barrio()).kmDesdeUce(),
                gusto,
                aparicionesPorGusto.get(gusto)));
    }

    private boolean quedaCercaDeCasa(String barrio) {
        return sector != null && ubicacionDe(sector).estaCercaDe(ubicacionDe(barrio));
    }

    private Ubicacion ubicacionDe(String nombre) {
        Catalogos.Barrio barrio = barrios.get(nombre);
        return new Ubicacion(barrio.latitud(), barrio.longitud());
    }

    public static Bloque bloqueDe(Turno turno) {
        return turno.esDeUnSoloDia()
                ? new Bloque(turno.fecha(), turno.desde(), turno.hasta())
                : new Bloque(Dia.valueOf(turno.dia()).deLaSemana(), turno.desde(), turno.hasta());
    }
}
