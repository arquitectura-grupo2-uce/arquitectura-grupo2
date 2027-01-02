package ec.edu.uce.camello.aplicacion.emparejamiento;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.entrada.ConsultarRecomendaciones;
import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.entrada.GuardarOfertas;
import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.entrada.ReservarHorario;
import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.ConsultaDeCatalogos;
import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.ConsultaDeCuentas;
import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.ConsultaDeOfertas;
import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.ExperienciaRepositorio;
import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.GuardadosRepositorio;
import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.OcupacionRepositorio;
import ec.edu.uce.camello.dominio.catalogos.Catalogos;
import ec.edu.uce.camello.dominio.cuentas.ClaseDelEstudiante;
import ec.edu.uce.camello.dominio.cuentas.PerfilDelEstudiante;
import ec.edu.uce.camello.dominio.emparejamiento.Bloque;
import ec.edu.uce.camello.dominio.emparejamiento.Dia;
import ec.edu.uce.camello.dominio.emparejamiento.EvaluadorDeOfertas;
import ec.edu.uce.camello.dominio.emparejamiento.FiltroDeRecomendaciones;
import ec.edu.uce.camello.dominio.emparejamiento.Ocupacion;
import ec.edu.uce.camello.dominio.emparejamiento.PaginaDeRecomendaciones;
import ec.edu.uce.camello.dominio.emparejamiento.PerfilParaAfinidad;
import ec.edu.uce.camello.dominio.emparejamiento.Recomendacion;
import ec.edu.uce.camello.dominio.emparejamiento.Semana;
import ec.edu.uce.camello.dominio.emparejamiento.TipoDeOcupacion;
import ec.edu.uce.camello.dominio.errores.CodigoDeError;
import ec.edu.uce.camello.dominio.errores.ErrorDeNegocio;
import ec.edu.uce.camello.dominio.ofertas.Oferta;

public class EmparejamientoServicio
        implements ConsultarRecomendaciones, GuardarOfertas, ReservarHorario {

    private final ConsultaDeOfertas ofertas;
    private final ConsultaDeCuentas cuentas;
    private final ConsultaDeCatalogos catalogos;
    private final OcupacionRepositorio ocupaciones;
    private final ExperienciaRepositorio experiencia;
    private final GuardadosRepositorio guardados;

    public EmparejamientoServicio(
            ConsultaDeOfertas ofertas,
            ConsultaDeCuentas cuentas,
            ConsultaDeCatalogos catalogos,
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

    @Override
    public PaginaDeRecomendaciones listar(
            long estudianteId, FiltroDeRecomendaciones filtro, int pagina, int tamano) {
        PerfilDelEstudiante perfil = exigirPerfil(estudianteId);
        Catalogos listas = catalogos.consultarCatalogos();
        EvaluadorDeOfertas evaluador = crearEvaluador(estudianteId, perfil, listas);
        List<String> habilidadesDeMiCarrera = habilidadesDe(perfil.carrera(), listas);

        List<Recomendacion> recomendaciones = ofertas.consultarPublicadas().stream()
                .map(evaluador::evaluar)
                .filter(recomendacion -> filtro.deja(recomendacion, habilidadesDeMiCarrera))
                .sorted(Recomendacion.ORDEN)
                .toList();
        return PaginaDeRecomendaciones.cortar(recomendaciones, pagina, tamano);
    }

    @Override
    public Recomendacion ver(long estudianteId, long ofertaId) {
        PerfilDelEstudiante perfil = exigirPerfil(estudianteId);
        return crearEvaluador(estudianteId, perfil, catalogos.consultarCatalogos())
                .evaluar(ofertas.buscarOferta(ofertaId));
    }

    @Override
    public void guardar(long estudianteId, long ofertaId) {
        ofertas.buscarOferta(ofertaId);
        guardados.guardar(estudianteId, ofertaId);
    }

    @Override
    public void quitar(long estudianteId, long ofertaId) {
        guardados.quitar(estudianteId, ofertaId);
    }

    /** Revisa solo las clases del estudiante; los trabajos aceptados ya se validan en Postulaciones. */
    @Override
    public boolean sigueCabiendo(long estudianteId, long ofertaId) {
        PerfilDelEstudiante perfil = exigirPerfil(estudianteId);
        Semana soloClases = new Semana(
                perfil.clases().stream().map(EmparejamientoServicio::ocupacionDe).toList());
        Bloque nuevo = EvaluadorDeOfertas.bloqueDe(ofertas.buscarOferta(ofertaId).turno());
        return soloClases.primerChoqueCon(nuevo).isEmpty();
    }

    @Override
    public void ocuparHorario(long estudianteId, long trabajoId, Oferta oferta) {
        ocupaciones.ocupar(estudianteId, trabajoId, oferta.titulo(), oferta.turno());
    }

    @Override
    public void liberarHorario(long trabajoId) {
        ocupaciones.liberar(trabajoId);
    }

    /** Al terminar, el horario queda libre y el estudiante gana experiencia en esa categoría. */
    @Override
    public void registrarTrabajoTerminado(long estudianteId, long trabajoId, String categoria) {
        ocupaciones.liberar(trabajoId);
        experiencia.sumarTerminado(estudianteId, trabajoId, categoria);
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
