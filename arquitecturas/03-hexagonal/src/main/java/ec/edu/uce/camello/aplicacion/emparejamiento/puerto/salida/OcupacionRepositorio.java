package ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida;

import java.util.List;

import ec.edu.uce.camello.dominio.emparejamiento.Ocupacion;
import ec.edu.uce.camello.dominio.ofertas.Turno;

public interface OcupacionRepositorio {

    List<Ocupacion> trabajosDe(long estudianteId);

    void bloquearSemanaDe(long estudianteId);

    void ocupar(long estudianteId, long trabajoId, String titulo, Turno turno);

    void liberar(long trabajoId);
}
