package ec.edu.uce.camello.adaptador.salida;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

final class ConcurrenciaDeContrato {

    private ConcurrenciaDeContrato() {
    }

    @SafeVarargs
    static <T> List<T> ejecutarEnParalelo(Callable<T>... tareas) throws Exception {
        CountDownLatch listos = new CountDownLatch(tareas.length);
        CountDownLatch arrancar = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(tareas.length)) {
            List<Future<T>> futuros = new ArrayList<>(tareas.length);
            for (Callable<T> tarea : tareas) {
                futuros.add(pool.submit(() -> {
                    listos.countDown();
                    if (!arrancar.await(10, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Se agotó la espera para arrancar en paralelo.");
                    }
                    return tarea.call();
                }));
            }
            if (!listos.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Los hilos de la prueba no estuvieron listos a tiempo.");
            }
            arrancar.countDown();
            List<T> resultados = new ArrayList<>(tareas.length);
            for (Future<T> futuro : futuros) {
                resultados.add(futuro.get(15, TimeUnit.SECONDS));
            }
            return resultados;
        }
    }
}
