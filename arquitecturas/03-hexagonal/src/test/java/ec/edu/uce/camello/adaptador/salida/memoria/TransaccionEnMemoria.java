package ec.edu.uce.camello.adaptador.salida.memoria;

import java.util.function.Supplier;

import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.Transaccion;

/** Solo ejecuta la acción. No deshace nada si falla: eso se prueba con PostgreSQL. */
public class TransaccionEnMemoria implements Transaccion {

    @Override
    public <T> T ejecutar(Supplier<T> accion) {
        return accion.get();
    }
}
