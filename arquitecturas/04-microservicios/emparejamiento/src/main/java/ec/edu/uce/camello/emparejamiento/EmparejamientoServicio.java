package ec.edu.uce.camello.emparejamiento;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;

import ec.edu.uce.camello.catalogos.CatalogoServicio;
import ec.edu.uce.camello.catalogos.Catalogos;
import ec.edu.uce.camello.clientes.CuentasRemotas;
import ec.edu.uce.camello.clientes.OfertasRemotas;
import ec.edu.uce.camello.cuentas.ClaseDelEstudiante;
import ec.edu.uce.camello.cuentas.PerfilDelEstudiante;
import ec.edu.uce.camello.errores.CodigoDeError;
import ec.edu.uce.camello.errores.ErrorDeNegocio;

@Service
public class EmparejamientoServicio {

    private final OfertasRemotas ofertas;
    private final CuentasRemotas cuentas;
    private final CatalogoServicio catalogos;
    private final OcupacionRepositorio ocupaciones;
    private final ExperienciaRepositorio experiencia;
    private final GuardadosRepositorio guardados;

    public EmparejamientoServicio(
            OfertasRemotas ofertas,
            CuentasRemotas cuentas,
            CatalogoServicio catalogos,
            OcupacionRepositorio ocupaciones,
            ExperienciaRepositorio experiencia,
            GuardadosRepositorio guardados) {
        this.ofertas = ofertas;
        this.cuentas = cuentas;
        this.catalogos = catalogos;
        this.ocupaciones = ocupaciones;
        this.experiencia = experiencia;
        this.guardados = guardados;
    }

    public PaginaDeRecomendaciones listarRecomendaciones(
            long estudianteId, FiltroDeRecomendaciones filtro, int pagina, int tamano) {
        PerfilDelEstudiante perfil = exigirPerfil(estudianteId);
        Catalogos listas = catalogos.consultarCatalogos();
        EvaluadorDeOfertas evaluador = crearEvaluador(estudianteId, perfil, listas);
        List<String> habilidadesDeMiCarrera = habilidadesDe(perfil.carrera(), listas);

        List<Recomendacion> recomendaciones = ofertas.buscarPublicadas().stream()
                .map(evaluador::evaluar)
                .filter(recomendacion -> filtro.deja(recomendacion, habilidadesDeMiCarrera))
                .sorted(Recomendacion.ORDEN)
                .toList();
        return PaginaDeRecomendaciones.cortar(recomendaciones, pagina, tamano);
    }

    public Recomendacion verRecomendacion(long estudianteId, long ofertaId) {
        PerfilDelEstudiante perfil = exigirPerfil(estudianteId);
        return crearEvaluador(estudianteId, perfil, catalogos.consultarCatalogos())
                .evaluar(ofertas.buscarOferta(ofertaId));
    }

    public void guardarOferta(long estudianteId, long ofertaId) {
        ofertas.buscarOferta(ofertaId);
        guardados.guardar(estudianteId, ofertaId);
    }

    public void quitarGuardada(long estudianteId, long ofertaId) {
        guardados.quitar(estudianteId, ofertaId);
    }

    private PerfilDelEstudiante exigirPerfil(long estudianteId) {
        return cuentas.buscarPerfil(estudianteId).orElseThrow(() -> new ErrorDeNegocio(
                CodigoDeError.PERFIL_INCOMPLETO, "Completa tu perfil para seguir."));
    }

    private EvaluadorDeOfertas crearEvaluador(
            long estudianteId, PerfilDelEstudiante perfil, Catalogos listas) {
        PerfilParaAfinidad paraAfinidad = new PerfilParaAfinidad(
                Set.copyOf(perfil.habilidades()),
                experiencia.terminadosPorCategoria(estudianteId),
                perfil.vecesPorGusto());
        return new EvaluadorDeOfertas(
                semanaDe(estudianteId, perfil),
                paraAfinidad,
                perfil.sector(),
                guardados.guardadasPor(estudianteId),
                listas);
    }

    private Semana semanaDe(long estudianteId, PerfilDelEstudiante perfil) {
        Stream<Ocupacion> clases = perfil.clases().stream().map(EmparejamientoServicio::ocupacionDe);
        return new Semana(Stream.concat(clases, ocupaciones.trabajosDe(estudianteId).stream()).toList());
    }

    private static Ocupacion ocupacionDe(ClaseDelEstudiante clase) {
        return new Ocupacion(TipoDeOcupacion.CLASE, clase.materia(), new Bloque(
                Dia.valueOf(clase.dia()).deLaSemana(), clase.desde(), clase.hasta()));
    }

    private static List<String> habilidadesDe(String carrera, Catalogos listas) {
        return listas.carreras().stream()
                .filter(opcion -> opcion.nombre().equals(carrera))
                .findFirst()
                .map(Catalogos.Carrera::habilidades)
                .orElse(List.of());
    }
}
