package ec.edu.uce.camello.cuentas;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ec.edu.uce.camello.catalogos.CatalogoServicio;
import ec.edu.uce.camello.catalogos.Catalogos;
import ec.edu.uce.camello.cuentas.dominio.ReglasDePerfilEstudiante;
import ec.edu.uce.camello.cuentas.dominio.Rol;
import ec.edu.uce.camello.errores.CodigoDeError;
import ec.edu.uce.camello.errores.ErrorDeNegocio;
import ec.edu.uce.camello.eventos.EventosDeCuentas;

/** Lee y guarda el perfil del estudiante; el sector solo sale en /estudiantes/yo. */
@Service
public class EstudianteServicio {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private final CuentaRepositorio cuentas;
    private final EstudianteRepositorio estudiantes;
    private final CatalogoServicio catalogos;
    private final NotasDeEstudiantes notas;
    private final EventosDeCuentas eventos;
    private final Clock reloj;

    public EstudianteServicio(
            CuentaRepositorio cuentas,
            EstudianteRepositorio estudiantes,
            CatalogoServicio catalogos,
            NotasDeEstudiantes notas,
            EventosDeCuentas eventos,
            Clock reloj) {
        this.cuentas = cuentas;
        this.estudiantes = estudiantes;
        this.catalogos = catalogos;
        this.notas = notas;
        this.eventos = eventos;
        this.reloj = reloj;
    }

    public Estudiante verMiPerfil(long cuentaId) {
        return armarPerfil(cuentaDeEstudiante(cuentaId));
    }

    @Transactional
    public Estudiante guardarMiPerfil(long cuentaId, EstudianteEditable datos) {
        Cuenta cuenta = cuentaDeEstudiante(cuentaId);
        Catalogos listas = catalogos.consultarCatalogos();
        ReglasDePerfilEstudiante.PerfilValidado perfil = ReglasDePerfilEstudiante.validar(
                datos,
                nombresDeCarreras(listas),
                nombresDeBarrios(listas),
                aparicionesDeGustos(listas),
                LocalDate.now(reloj));
        estudiantes.guardarPerfil(cuentaId, perfil);
        eventos.encolarPerfilActualizado(cuentaId, Rol.ESTUDIANTE);
        return armarPerfil(cuenta);
    }

    private Cuenta cuentaDeEstudiante(long cuentaId) {
        Cuenta cuenta = cuentas.buscarPorId(cuentaId)
                .orElseThrow(EstudianteServicio::noExiste);
        if (cuenta.rol() != Rol.ESTUDIANTE) {
            throw new ErrorDeNegocio(CodigoDeError.SIN_PERMISO, "Esta acción no te corresponde.");
        }
        return cuenta;
    }

    private Estudiante armarPerfil(Cuenta cuenta) {
        String fotoUrl = cuentas.buscarFotoUrl(cuenta.id()).orElse("");
        EstudianteEditable perfil = estudiantes.buscarPerfil(cuenta.id())
                .map(EstudianteServicio::aEditable)
                .orElse(null);
        Nota nota = notas.notaDelEstudiante(cuenta.id());
        return new Estudiante(
                cuenta.id(),
                cuenta.rol(),
                cuenta.nombre(),
                cuenta.correo(),
                cuenta.correoVerificado(),
                fotoUrl,
                perfil,
                nota);
    }

    private static EstudianteEditable aEditable(EstudianteRepositorio.PerfilGuardado perfil) {
        List<Clase> clases = perfil.clases().stream()
                .map(clase -> new Clase(
                        clase.dia(),
                        clase.desde().format(HORA),
                        clase.hasta().format(HORA),
                        clase.materia()))
                .toList();
        return new EstudianteEditable(
                perfil.carrera(),
                perfil.semestre(),
                perfil.fechaNacimiento().toString(),
                perfil.habilidades(),
                perfil.sector(),
                clases,
                perfil.elecciones());
    }

    private static Set<String> nombresDeCarreras(Catalogos listas) {
        return listas.carreras().stream()
                .map(Catalogos.Carrera::nombre)
                .collect(Collectors.toSet());
    }

    private static Set<String> nombresDeBarrios(Catalogos listas) {
        return listas.barrios().stream()
                .map(Catalogos.Barrio::nombre)
                .collect(Collectors.toSet());
    }

    private static Map<String, Integer> aparicionesDeGustos(Catalogos listas) {
        return listas.gustos().stream()
                .collect(Collectors.toMap(
                        Catalogos.Gusto::codigo, Catalogos.Gusto::aparicionesEnElJuego));
    }

    private static ErrorDeNegocio noExiste() {
        return new ErrorDeNegocio(CodigoDeError.NO_EXISTE, "No encontramos lo que buscas.");
    }
}
