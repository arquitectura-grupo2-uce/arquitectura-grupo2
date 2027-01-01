package ec.edu.uce.camello.adaptador.salida.persistencia;

import java.util.function.Supplier;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.Transaccion;

@Component
public class TransaccionSpring implements Transaccion {

    private final TransactionTemplate transacciones;

    public TransaccionSpring(@Qualifier("transaccionPostulaciones") TransactionTemplate transacciones) {
        this.transacciones = transacciones;
    }

    @Override
    public <T> T ejecutar(Supplier<T> accion) {
        return transacciones.execute(estado -> accion.get());
    }
}
