package ec.edu.uce.camello.adaptador.salida.memoria;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.ConsultaDeCuentas;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.ConsultaDeParticipantes;
import ec.edu.uce.camello.dominio.cuentas.DatosDelPostulante;
import ec.edu.uce.camello.dominio.cuentas.PerfilDelEstudiante;
import ec.edu.uce.camello.dominio.cuentas.Rol;
import ec.edu.uce.camello.dominio.errores.CodigoDeError;
import ec.edu.uce.camello.dominio.errores.ErrorDeNegocio;

public class CuentasEnMemoria implements ConsultaDeCuentas, ConsultaDeParticipantes {

    private final Map<Long, PerfilDelEstudiante> perfiles = new HashMap<>();
    private final Map<Long, DatosDelPostulante> postulantes = new HashMap<>();
    private final Map<Long, String> direcciones = new HashMap<>();

    public void agregarEstudiante(DatosDelPostulante datos, PerfilDelEstudiante perfil) {
        postulantes.put(datos.id(), datos);
        perfiles.put(datos.id(), perfil);
    }

    public void agregarNegocio(long negocioId, String direccion) {
        direcciones.put(negocioId, direccion);
    }

    @Override
    public Optional<PerfilDelEstudiante> buscarPerfil(long estudianteId) {
        return Optional.ofNullable(perfiles.get(estudianteId));
    }

    @Override
    public DatosDelPostulante buscarPostulante(long estudianteId) {
        return exigir(postulantes.get(estudianteId));
    }

    @Override
    public String buscarDireccion(long negocioId) {
        return exigir(direcciones.get(negocioId));
    }

    @Override
    public Rol buscarRol(long cuentaId) {
        if (postulantes.containsKey(cuentaId)) {
            return Rol.ESTUDIANTE;
        }
        exigir(direcciones.get(cuentaId));
        return Rol.EMPLEADOR;
    }

    private static <T> T exigir(T dato) {
        if (dato == null) {
            throw new ErrorDeNegocio(CodigoDeError.NO_EXISTE, "No encontramos lo que buscas.");
        }
        return dato;
    }
}
