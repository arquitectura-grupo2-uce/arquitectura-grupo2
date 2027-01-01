package ec.edu.uce.camello.adaptador.salida.persistencia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.entrada.ReservarHorario;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.GestionDeOfertas;
import ec.edu.uce.camello.dominio.cuentas.Rol;
import ec.edu.uce.camello.dominio.ofertas.Oferta;
import ec.edu.uce.camello.ofertas.OfertaServicio;
import ec.edu.uce.pruebas.PruebaConDatos;

class BandejaDeSalidaIntegracionTest extends PruebaConDatos {

    @MockitoSpyBean
    private GestionDeOfertas gestionDeOfertas;

    @Autowired
    private OfertaServicio ofertaServicio;

    @Autowired
    private ReservarHorario horario;

    @Autowired
    private BandejaDeSalidaJdbc bandeja;

    @AfterEach
    void restaurarEspia() {
        reset(gestionDeOfertas);
    }

    @Test
    void entregaFallidaNoRevierteLaPeticionYSeReintentaLuego() throws Exception {
        long dani = crearADani();
        long ana = crearCuenta(Rol.ESTUDIANTE, "Ana Vaca");
        completarPerfil(ana, List.of("Páginas web"));
        long negocio = crearNegocio("Cafetería Central", "La Gasca");
        long oferta = crearOferta(negocio, "Página web", "PAGINAS_WEB",
                "MARTES", "14:00", "18:00", "Páginas web");

        String sesionDani = sesionDe(dani, Rol.ESTUDIANTE);
        String sesionAna = sesionDe(ana, Rol.ESTUDIANTE);
        String sesionNegocio = sesionDe(negocio, Rol.EMPLEADOR);

        mockMvc.perform(post("/postulaciones").header("Authorization", sesionDani)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ofertaId\": " + oferta + "}"))
                .andExpect(status().isCreated());
        long postulacionDani = jdbcPostulaciones.queryForObject(
                "SELECT id FROM postulacion WHERE estudiante_id = ?", Long.class, dani);

        doThrow(new RuntimeException("Mongo Ofertas caído"))
                .when(gestionDeOfertas).cerrarOferta(oferta);

        mockMvc.perform(put("/postulaciones/{id}/estado", postulacionDani)
                        .header("Authorization", sesionNegocio)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\": \"ACEPTADA\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ACEPTADA"));

        assertThat(estadoDeOfertaEnBase(oferta)).isEqualTo("PUBLICADA");
        Map<String, Object> evento = jdbcPostulaciones.queryForMap(
                "SELECT intentos, ultimo_error, publicado_en FROM evento_saliente");
        assertThat(((Number) evento.get("intentos")).intValue()).isEqualTo(1);
        assertThat((String) evento.get("ultimo_error")).contains("Mongo Ofertas caído");
        assertThat(evento.get("publicado_en")).isNull();

        // Aunque Ofertas aún no se entere, postular debe responder OFERTA_CERRADA.
        mockMvc.perform(post("/postulaciones").header("Authorization", sesionAna)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ofertaId\": " + oferta + "}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("OFERTA_CERRADA"));

        reset(gestionDeOfertas);
        jdbcPostulaciones.update("UPDATE evento_saliente SET proximo_intento = now() - interval '1 second'");
        bandeja.reintentarPendientes();

        assertThat(estadoDeOfertaEnBase(oferta)).isEqualTo("CERRADA");
        assertThat(contarBloquesOcupados(dani)).isEqualTo(1);
        assertThat(jdbcPostulaciones.queryForObject(
                "SELECT count(*) FROM evento_saliente WHERE publicado_en IS NULL", Integer.class))
                .isZero();
    }

    @Test
    void aceptarYDeshacerEnOrdenConEntregaAtrasadaSinFrenarOtrasOfertas() throws Exception {
        long dani = crearADani();
        long ana = crearCuenta(Rol.ESTUDIANTE, "Ana Vaca");
        completarPerfil(ana, List.of("Excel"));
        long negocio = crearNegocio("Cafetería Central", "La Gasca");
        long oferta1 = crearOferta(negocio, "Página web", "PAGINAS_WEB",
                "MARTES", "14:00", "18:00", "Páginas web");
        long oferta2 = crearOferta(negocio, "Inventario", "INVENTARIO",
                "JUEVES", "14:00", "18:00", "Excel");

        String sesionDani = sesionDe(dani, Rol.ESTUDIANTE);
        String sesionAna = sesionDe(ana, Rol.ESTUDIANTE);
        String sesionNegocio = sesionDe(negocio, Rol.EMPLEADOR);

        mockMvc.perform(post("/postulaciones").header("Authorization", sesionDani)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ofertaId\": " + oferta1 + "}"))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/postulaciones").header("Authorization", sesionAna)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ofertaId\": " + oferta2 + "}"))
                .andExpect(status().isCreated());

        long postulacion1 = jdbcPostulaciones.queryForObject(
                "SELECT id FROM postulacion WHERE oferta_id = ?", Long.class, oferta1);
        long postulacion2 = jdbcPostulaciones.queryForObject(
                "SELECT id FROM postulacion WHERE oferta_id = ?", Long.class, oferta2);

        // Falla el cierre de oferta1 al aceptar: evento 1 queda pendiente.
        doThrow(new RuntimeException("Falla temporal oferta1"))
                .when(gestionDeOfertas).cerrarOferta(oferta1);

        mockMvc.perform(put("/postulaciones/{id}/estado", postulacion1)
                        .header("Authorization", sesionNegocio)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\": \"ACEPTADA\"}"))
                .andExpect(status().isOk());

        // Se deshace oferta1 mientras evento 1 sigue fallando: evento 2 (DESHECHA) no debe adelantarse.
        mockMvc.perform(put("/postulaciones/{id}/estado", postulacion1)
                        .header("Authorization", sesionNegocio)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\": \"ENVIADA\"}"))
                .andExpect(status().isOk());

        // Mientras tanto, oferta2 se acepta y sí debe entregarse sin quedar bloqueada por oferta1.
        mockMvc.perform(put("/postulaciones/{id}/estado", postulacion2)
                        .header("Authorization", sesionNegocio)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\": \"ACEPTADA\"}"))
                .andExpect(status().isOk());

        assertThat(estadoDeOfertaEnBase(oferta2)).isEqualTo("CERRADA");
        assertThat(contarBloquesOcupados(ana)).isEqualTo(1);
        assertThat(jdbcPostulaciones.queryForList(
                "SELECT tipo FROM evento_saliente WHERE publicado_en IS NULL ORDER BY id", String.class))
                .containsExactly("POSTULACION_ACEPTADA", "ELECCION_DESHECHA");

        // Se recupera oferta1: evento 1 (ACEPTADA) y luego evento 2 (DESHECHA) se aplican en orden exacto.
        reset(gestionDeOfertas);
        jdbcPostulaciones.update("UPDATE evento_saliente SET proximo_intento = now() - interval '1 second'");
        bandeja.reintentarPendientes();

        assertThat(estadoDeOfertaEnBase(oferta1)).isEqualTo("PUBLICADA");
        assertThat(contarBloquesOcupados(dani)).isZero();
        assertThat(jdbcPostulaciones.queryForObject(
                "SELECT count(*) FROM evento_saliente WHERE publicado_en IS NULL", Integer.class))
                .isZero();
    }

    @Test
    void eventoRepetidoNoDuplicaBloquesNiExperiencia() {
        long dani = crearADani();
        long negocio = crearNegocio("Cafetería Central", "La Gasca");
        long ofertaId = crearOferta(negocio, "Página web", "PAGINAS_WEB",
                "MARTES", "14:00", "18:00", "Páginas web");
        Oferta oferta = ofertaServicio.buscarOferta(ofertaId);

        long trabajoId = 500L;
        horario.ocuparHorario(dani, trabajoId, oferta);
        horario.ocuparHorario(dani, trabajoId, oferta);
        assertThat(contarBloquesOcupados(dani)).isEqualTo(1);

        horario.registrarTrabajoTerminado(dani, trabajoId, "PAGINAS_WEB");
        horario.registrarTrabajoTerminado(dani, trabajoId, "PAGINAS_WEB");
        assertThat(contarBloquesOcupados(dani)).isZero();
        assertThat(experienciaEnBase(dani, "PAGINAS_WEB")).isEqualTo(1);

        horario.liberarHorario(trabajoId);
        horario.liberarHorario(trabajoId);
        assertThat(contarBloquesOcupados(dani)).isZero();

        // Condicional por estado: reabrir cuando ya está PUBLICADA no cambia nada, cerrar dos veces tampoco.
        ofertaServicio.reabrirOferta(ofertaId);
        assertThat(estadoDeOfertaEnBase(ofertaId)).isEqualTo("PUBLICADA");
        ofertaServicio.cerrarOferta(ofertaId);
        ofertaServicio.cerrarOferta(ofertaId);
        assertThat(estadoDeOfertaEnBase(ofertaId)).isEqualTo("CERRADA");
    }
}
