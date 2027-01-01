package ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida;

import java.util.List;

import ec.edu.uce.camello.dominio.emparejamiento.Bloque;
import ec.edu.uce.camello.dominio.ofertas.Turno;

public interface HorarioAceptadoRepositorio {

    void bloquearOfertaYEstudiante(long ofertaId, long estudianteId);

    void bloquearOferta(long ofertaId);

    List<Bloque> bloquesDe(long estudianteId);

    void guardar(long trabajoId, long estudianteId, Turno turno);

    void borrar(long trabajoId);
}
