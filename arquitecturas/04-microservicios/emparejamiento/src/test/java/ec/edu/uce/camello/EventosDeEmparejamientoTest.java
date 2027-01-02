package ec.edu.uce.camello;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import ec.edu.uce.camello.emparejamiento.ExperienciaRepositorio;
import ec.edu.uce.camello.emparejamiento.Ocupacion;
import ec.edu.uce.camello.emparejamiento.OcupacionRepositorio;
import ec.edu.uce.camello.eventos.ManejadorDeEventos;

class EventosDeEmparejamientoTest extends PruebaEmparejamientoBase {

    private static final String ACEPTADA = """
            {
              "id": "11111111-1111-1111-1111-111111111111",
              "tipo": "PostulacionAceptada",
              "version": 1,
              "ocurridoEn": "2026-12-30T15:00:00Z",
              "datos": {
                "postulacionId": 1,
                "ofertaId": 200,
                "estudianteId": 10,
                "trabajoId": 501,
                "tituloOferta": "Soporte técnico en una librería",
                "turno": {"tipo": "SEMANAL", "dia": "LUNES", "desde": "14:00", "hasta": "18:00"},
                "categoria": "SOPORTE_TECNICO"
              }
            }
            """;

    private static final String DESHECHA = """
            {
              "id": "22222222-2222-2222-2222-222222222222",
              "tipo": "EleccionDeshecha",
              "version": 1,
              "ocurridoEn": "2026-12-30T15:05:00Z",
              "datos": {
                "postulacionId": 1,
                "ofertaId": 200,
                "estudianteId": 10,
                "trabajoId": 501
              }
            }
            """;

    private static final String TERMINADO = """
            {
              "id": "33333333-3333-3333-3333-333333333333",
              "tipo": "TrabajoTerminado",
              "version": 1,
              "ocurridoEn": "2026-12-30T16:00:00Z",
              "datos": {
                "trabajoId": 501,
                "ofertaId": 200,
                "estudianteId": 10,
                "categoria": "SOPORTE_TECNICO"
              }
            }
            """;

    @Autowired
    private ManejadorDeEventos manejador;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private OcupacionRepositorio ocupaciones;

    @Autowired
    private ExperienciaRepositorio experiencia;

    @BeforeEach
    void limpiar() {
        jdbcTemplate.update("DELETE FROM bloque_ocupado");
        jdbcTemplate.update("DELETE FROM experiencia");
        jdbcTemplate.update("DELETE FROM evento_procesado");
    }

    @Test
    void recibirDosVecesElMismoEventoNoCambiaElResultado() {
        manejador.recibir(ACEPTADA);
        manejador.recibir(ACEPTADA);

        List<Ocupacion> ocupadas = ocupaciones.trabajosDe(10);
        assertEquals(1, ocupadas.size());
        assertEquals("Soporte técnico en una librería", ocupadas.getFirst().nombre());
        assertEquals(1, contar("evento_procesado"));

        manejador.recibir(DESHECHA);
        manejador.recibir(DESHECHA);
        assertEquals(0, ocupaciones.trabajosDe(10).size());
        assertEquals(2, contar("evento_procesado"));

        // Un evento viejo que vuelve a llegar (mismo id) se ignora y no vuelve a ocupar.
        manejador.recibir(ACEPTADA);
        assertEquals(0, ocupaciones.trabajosDe(10).size());
        assertEquals(2, contar("evento_procesado"));
    }

    @Test
    void trabajoTerminadoLiberaElHorarioYSumaExperienciaUnaSolaVez() {
        manejador.recibir(ACEPTADA);
        manejador.recibir(TERMINADO);
        manejador.recibir(TERMINADO);

        assertEquals(0, ocupaciones.trabajosDe(10).size());
        Map<String, Integer> experiencia = experienciaDe(10);
        assertEquals(Map.of("SOPORTE_TECNICO", 1), experiencia);
        assertEquals(2, contar("evento_procesado"));
    }

    @Test
    void unEventoInvalidoODeOtroTipoNoRompeElConsumidor() {
        String desconocido = """
                {"id":"44444444-4444-4444-4444-444444444444","tipo":"OfertaPublicada",
                 "version":1,"ocurridoEn":"2026-12-30T15:00:00Z","datos":{}}
                """;
        String sinDatos = """
                {"id":"55555555-5555-5555-5555-555555555555","tipo":"PostulacionAceptada",
                 "version":1,"ocurridoEn":"2026-12-30T15:00:00Z","datos":{"estudianteId":10}}
                """;

        manejador.recibir("esto no es json");
        manejador.recibir("{}");
        manejador.recibir(desconocido);
        manejador.recibir(sinDatos);

        assertEquals(0, contar("bloque_ocupado"));
        assertEquals(0, contar("evento_procesado"));
    }

    private int contar(String tabla) {
        Integer total = jdbcTemplate.queryForObject("SELECT count(*) FROM " + tabla, Integer.class);
        return total == null ? 0 : total;
    }

    private Map<String, Integer> experienciaDe(long estudianteId) {
        return experiencia.terminadosPorCategoria(estudianteId);
    }
}
