package ec.edu.uce.camello.adaptador.salida.persistencia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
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

    @MockitoSpyBean
    private ReservarHorario horario;

    @Autowired
    private BandejaDeSalidaJdbc bandeja;

    @AfterEach
    void restaurarEspia() {
        reset(gestionDeOfertas, horario);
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

        doThrow(new RuntimeException("Ofertas caído"))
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
        assertThat((String) evento.get("ultimo_error")).contains("Ofertas caído");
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
    void unSqlAlMarcarPublicadoSeRegistraComoFalloYNoFrenaAAOtrasOfertas() throws Exception {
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

        // Trigger temporal: cualquier UPDATE que intente poner publicado_en en el evento de
        // oferta1 falla con SQLException. El de oferta2 no lo toca.
        jdbcPostulaciones.execute("""
                CREATE FUNCTION funcion_fallo_publicado_prueba() RETURNS trigger AS $$
                BEGIN
                  IF NEW.publicado_en IS NOT NULL AND OLD.oferta_id = %d THEN
                    RAISE EXCEPTION 'fallo simulado al marcar publicado';
                  END IF;
                  RETURN NEW;
                END;
                $$ LANGUAGE plpgsql
                """.formatted(oferta1));
        jdbcPostulaciones.execute("""
                CREATE TRIGGER trigger_fallo_publicado_prueba
                BEFORE UPDATE ON evento_saliente
                FOR EACH ROW EXECUTE FUNCTION funcion_fallo_publicado_prueba()
                """);
        try {
            mockMvc.perform(put("/postulaciones/{id}/estado", postulacion1)
                            .header("Authorization", sesionNegocio)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"estado\": \"ACEPTADA\"}"))
                    .andExpect(status().isOk());

            // Se acepta la otra oferta: su evento no debe quedar frenado por el fallo anterior.
            mockMvc.perform(put("/postulaciones/{id}/estado", postulacion2)
                            .header("Authorization", sesionNegocio)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"estado\": \"ACEPTADA\"}"))
                    .andExpect(status().isOk());

            // El evento de oferta1 falló al marcarse publicado: fallo registrado con su detalle.
            Map<String, Object> evento1 = jdbcPostulaciones.queryForMap(
                    "SELECT intentos, ultimo_error, publicado_en FROM evento_saliente WHERE oferta_id = ?",
                    oferta1);
            assertThat(((Number) evento1.get("intentos")).intValue()).isEqualTo(1);
            assertThat((String) evento1.get("ultimo_error")).contains("fallo simulado al marcar publicado");
            assertThat(evento1.get("publicado_en")).isNull();

            // La petición no falló y la otra oferta sí se entregó de inmediato.
            assertThat(jdbcPostulaciones.queryForObject(
                    "SELECT publicado_en IS NOT NULL FROM evento_saliente WHERE oferta_id = ?",
                    Boolean.class, oferta2)).isTrue();
            assertThat(estadoDeOfertaEnBase(oferta2)).isEqualTo("CERRADA");
            assertThat(contarBloquesOcupados(ana)).isEqualTo(1);

            // Se retira el trigger y se reintenta: termina publicado sin aplicar dos veces el efecto.
            jdbcPostulaciones.execute(
                    "DROP TRIGGER IF EXISTS trigger_fallo_publicado_prueba ON evento_saliente");
            jdbcPostulaciones.update(
                    "UPDATE evento_saliente SET proximo_intento = now() - interval '1 second'");
            bandeja.reintentarPendientes();

            assertThat(jdbcPostulaciones.queryForObject(
                    "SELECT publicado_en IS NOT NULL FROM evento_saliente WHERE oferta_id = ?",
                    Boolean.class, oferta1)).isTrue();
            assertThat(estadoDeOfertaEnBase(oferta1)).isEqualTo("CERRADA");
            assertThat(contarBloquesOcupados(dani)).isEqualTo(1);
            assertThat(jdbcPostulaciones.queryForObject(
                    "SELECT intentos FROM evento_saliente WHERE oferta_id = ?", Integer.class, oferta1))
                    .isEqualTo(1);
        } finally {
            jdbcPostulaciones.execute(
                    "DROP TRIGGER IF EXISTS trigger_fallo_publicado_prueba ON evento_saliente");
            jdbcPostulaciones.execute("DROP FUNCTION IF EXISTS funcion_fallo_publicado_prueba()");
        }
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

    @Test
    void deshacerSinEntregarElAvisoPermitePostularYAceptarAOtraPersona() throws Exception {
        long dani = crearADani();
        long ana = crearCuenta(Rol.ESTUDIANTE, "Ana Vaca");
        completarPerfil(ana, List.of("Páginas web"));
        long carlos = crearCuenta(Rol.ESTUDIANTE, "Carlos Ruiz");
        completarPerfil(carlos, List.of("Páginas web"));
        long negocio = crearNegocio("Cafetería Central", "La Gasca");
        long oferta = crearOferta(negocio, "Página web", "PAGINAS_WEB",
                "MARTES", "14:00", "18:00", "Páginas web");

        String sesionDani = sesionDe(dani, Rol.ESTUDIANTE);
        String sesionAna = sesionDe(ana, Rol.ESTUDIANTE);
        String sesionCarlos = sesionDe(carlos, Rol.ESTUDIANTE);
        String sesionNegocio = sesionDe(negocio, Rol.EMPLEADOR);

        mockMvc.perform(post("/postulaciones").header("Authorization", sesionDani)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ofertaId\": " + oferta + "}"))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/postulaciones").header("Authorization", sesionAna)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ofertaId\": " + oferta + "}"))
                .andExpect(status().isCreated());

        long postulacionDani = jdbcPostulaciones.queryForObject(
                "SELECT id FROM postulacion WHERE estudiante_id = ?", Long.class, dani);
        long postulacionAna = jdbcPostulaciones.queryForObject(
                "SELECT id FROM postulacion WHERE estudiante_id = ?", Long.class, ana);

        mockMvc.perform(put("/postulaciones/{id}/estado", postulacionDani)
                        .header("Authorization", sesionNegocio)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\": \"ACEPTADA\"}"))
                .andExpect(status().isOk());
        assertThat(estadoDeOfertaEnBase(oferta)).isEqualTo("CERRADA");

        // Se cae la entrega de ELECCION_DESHECHA: Ofertas y Emparejamiento todavía ven la oferta cerrada.
        doThrow(new RuntimeException("Emparejamiento caído"))
                .when(horario).liberarHorario(anyLong());

        mockMvc.perform(put("/postulaciones/{id}/estado", postulacionDani)
                        .header("Authorization", sesionNegocio)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\": \"ENVIADA\"}"))
                .andExpect(status().isOk());
        assertThat(estadoDeOfertaEnBase(oferta)).isEqualTo("CERRADA");

        // Carlos puede postular y el negocio puede aceptar a Ana sin esperar el aviso pendiente.
        mockMvc.perform(post("/postulaciones").header("Authorization", sesionCarlos)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ofertaId\": " + oferta + "}"))
                .andExpect(status().isCreated());
        mockMvc.perform(put("/postulaciones/{id}/estado", postulacionAna)
                        .header("Authorization", sesionNegocio)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\": \"ACEPTADA\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ACEPTADA"));
    }

    @Test
    void deshacerSinEntregarElAvisoPermiteVolverAAceptarAlMismoEstudiante() throws Exception {
        long dani = crearADani();
        long negocio = crearNegocio("Cafetería Central", "La Gasca");
        long oferta = crearOferta(negocio, "Página web", "PAGINAS_WEB",
                "MARTES", "14:00", "18:00", "Páginas web");

        String sesionDani = sesionDe(dani, Rol.ESTUDIANTE);
        String sesionNegocio = sesionDe(negocio, Rol.EMPLEADOR);

        mockMvc.perform(post("/postulaciones").header("Authorization", sesionDani)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ofertaId\": " + oferta + "}"))
                .andExpect(status().isCreated());
        long postulacionDani = jdbcPostulaciones.queryForObject(
                "SELECT id FROM postulacion WHERE estudiante_id = ?", Long.class, dani);

        mockMvc.perform(put("/postulaciones/{id}/estado", postulacionDani)
                        .header("Authorization", sesionNegocio)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\": \"ACEPTADA\"}"))
                .andExpect(status().isOk());

        // Se cae la entrega de ELECCION_DESHECHA: en Emparejamiento todavía queda su bloque ocupado
        // y en Ofertas sigue cerrada, pero en Postulaciones el estudiante ya quedó libre.
        doThrow(new RuntimeException("Emparejamiento caído"))
                .when(horario).liberarHorario(anyLong());

        mockMvc.perform(put("/postulaciones/{id}/estado", postulacionDani)
                        .header("Authorization", sesionNegocio)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\": \"ENVIADA\"}"))
                .andExpect(status().isOk());
        assertThat(contarBloquesOcupados(dani)).isEqualTo(1);
        assertThat(estadoDeOfertaEnBase(oferta)).isEqualTo("CERRADA");

        mockMvc.perform(put("/postulaciones/{id}/estado", postulacionDani)
                        .header("Authorization", sesionNegocio)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\": \"ACEPTADA\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ACEPTADA"));
    }
}
