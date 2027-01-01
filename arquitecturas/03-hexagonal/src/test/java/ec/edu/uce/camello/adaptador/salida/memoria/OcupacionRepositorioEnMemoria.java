package ec.edu.uce.camello.adaptador.salida.memoria;

import java.util.ArrayList;
import java.util.List;

import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.OcupacionRepositorio;
import ec.edu.uce.camello.dominio.emparejamiento.EvaluadorDeOfertas;
import ec.edu.uce.camello.dominio.emparejamiento.Ocupacion;
import ec.edu.uce.camello.dominio.emparejamiento.TipoDeOcupacion;
import ec.edu.uce.camello.dominio.ofertas.Turno;

public class OcupacionRepositorioEnMemoria implements OcupacionRepositorio {

    private record BloqueOcupado(long estudianteId, long trabajoId, Ocupacion ocupacion) {
    }

    private final List<BloqueOcupado> bloques = new ArrayList<>();

    @Override
    public List<Ocupacion> trabajosDe(long estudianteId) {
        return bloques.stream()
                .filter(bloque -> bloque.estudianteId() == estudianteId)
                .map(BloqueOcupado::ocupacion)
                .toList();
    }

    /** Las pruebas usan un solo hilo, así que no hay nadie a quien hacer esperar. */
    @Override
    public void bloquearSemanaDe(long estudianteId) {
    }

    @Override
    public void ocupar(long estudianteId, long trabajoId, String titulo, Turno turno) {
        bloques.add(new BloqueOcupado(estudianteId, trabajoId, new Ocupacion(
                TipoDeOcupacion.TRABAJO, titulo, EvaluadorDeOfertas.bloqueDe(turno))));
    }

    @Override
    public void liberar(long trabajoId) {
        bloques.removeIf(bloque -> bloque.trabajoId() == trabajoId);
    }
}
