package ec.edu.uce.camello.aplicacion.emparejamiento.puerto.entrada;

public interface GuardarOfertas {

    void guardar(long estudianteId, long ofertaId);

    void quitar(long estudianteId, long ofertaId);
}
