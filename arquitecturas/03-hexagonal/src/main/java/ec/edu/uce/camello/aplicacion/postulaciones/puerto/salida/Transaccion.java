package ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida;

import java.util.function.Supplier;

public interface Transaccion {

    <T> T ejecutar(Supplier<T> accion);
}
