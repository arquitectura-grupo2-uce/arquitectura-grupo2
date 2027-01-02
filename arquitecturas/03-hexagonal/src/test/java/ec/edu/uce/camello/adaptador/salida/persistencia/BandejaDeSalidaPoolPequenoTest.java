package ec.edu.uce.camello.adaptador.salida.persistencia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import ec.edu.uce.camello.CamelloApplication;
import ec.edu.uce.camello.dominio.cuentas.Rol;
import ec.edu.uce.pruebas.PruebaConDatos;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(
        classes = CamelloApplication.class,
        properties = {
                "camello.datos.postulaciones.hikari.maximum-pool-size=2",
                "camello.datos.postulaciones.hikari.connection-timeout=3000"
        })
class BandejaDeSalidaPoolPequenoTest extends PruebaConDatos {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final int HILOS = 12;

    @Autowired
    private BandejaDeSalidaJdbc bandeja;

    @Test
    void noAgotaElPoolCuandoHayMasHilosAceptandoQueConexionesDisponibles() throws Exception {
        long negocio = crearNegocio("Cafetería Central", "La Gasca");
        String sesionNegocio = sesionDe(negocio, Rol.EMPLEADOR);
        List<Long> ofertas = new ArrayList<>();
        List<Long> estudiantes = new ArrayList<>();
        List<Long> postulaciones = new ArrayList<>();

        for (int i = 0; i < HILOS; i++) {
            long estudiante = crearCuenta(Rol.ESTUDIANTE, "Estudiante " + i);
            completarPerfil(estudiante, List.of("Páginas web"));
            long oferta = crearOferta(negocio, "Oferta " + i, "PAGINAS_WEB",
                    "MARTES", "14:00", "18:00", "Páginas web");
            MvcResult postulada = mockMvc.perform(post("/postulaciones")
                            .header("Authorization", sesionDe(estudiante, Rol.ESTUDIANTE))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"ofertaId\": " + oferta + "}"))
                    .andExpect(status().isCreated())
                    .andReturn();
            long postulacionId = JSON.readTree(
                    postulada.getResponse().getContentAsString(StandardCharsets.UTF_8)).get("id").asLong();
            ofertas.add(oferta);
            estudiantes.add(estudiante);
            postulaciones.add(postulacionId);
        }

        CountDownLatch listos = new CountDownLatch(HILOS);
        CountDownLatch arrancar = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(HILOS);
        try {
            List<Future<Integer>> futuros = new ArrayList<>();
            for (long postulacionId : postulaciones) {
                Callable<Integer> tarea = () -> {
                    listos.countDown();
                    arrancar.await();
                    return mockMvc.perform(put("/postulaciones/{id}/estado", postulacionId)
                                    .header("Authorization", sesionNegocio)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"estado\": \"ACEPTADA\"}"))
                            .andReturn()
                            .getResponse()
                            .getStatus();
                };
                futuros.add(pool.submit(tarea));
            }
            listos.await();
            arrancar.countDown();

            for (Future<Integer> futuro : futuros) {
                assertThat(futuro.get()).isEqualTo(200);
            }
        } finally {
            pool.shutdownNow();
        }

        bandeja.publicarPendientes();

        assertThat(jdbcPostulaciones.queryForObject("SELECT count(*) FROM trabajo", Integer.class))
                .isEqualTo(HILOS);
        assertThat(jdbcPostulaciones.queryForObject(
                "SELECT count(*) FROM evento_saliente WHERE publicado_en IS NULL", Integer.class))
                .isZero();
        for (int i = 0; i < HILOS; i++) {
            assertThat(estadoDeOfertaEnBase(ofertas.get(i))).isEqualTo("CERRADA");
            assertThat(contarBloquesOcupados(estudiantes.get(i))).isEqualTo(1);
        }
    }
}
