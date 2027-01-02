package ec.edu.uce.camello.emparejamiento;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import ec.edu.uce.camello.cuentas.dominio.Rol;
import ec.edu.uce.pruebas.PruebaConDatos;

class RecomendacionControladorTest extends PruebaConDatos {

    private long dani;
    private String sesion;
    private long soporte;
    private long paginas;
    private long inventario;

    @BeforeEach
    void prepararLosEjemplosDelContrato() {
        jdbcTemplate.update("UPDATE ofertas.oferta SET estado = 'CERRADA'");
        dani = crearADani();
        agregarClase(dani, "MIERCOLES", "09:00", "11:00", "Programación Web");
        sesion = sesionDe(dani, Rol.ESTUDIANTE);
        soporte = crearOferta(crearNegocio("Librería El Portal", "La Floresta"),
                "Soporte técnico en una librería", "SOPORTE_TECNICO", "LUNES", "14:00", "18:00",
                "Computadoras", "Redes");
        paginas = crearOferta(crearNegocio("Cafetería Central", "La Gasca"),
                "Página web de la cafetería", "PAGINAS_WEB", "MARTES", "14:00", "18:00",
                "Páginas web");
        inventario = crearOferta(crearNegocio("Minimarket Sol", "Miraflores"),
                "Inventario del minimarket", "INVENTARIO", "MIERCOLES", "10:00", "13:00",
                "Excel", "Inventario");
    }

    @Test
    void ordenaYPuntuaLosEjemplosDelContrato() throws Exception {
        pedir(get("/recomendaciones"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.elementos[*].oferta.id")
                        .value(contains((int) paginas, (int) soporte, (int) inventario)))
                .andExpect(jsonPath("$.elementos[*].afinidad.total").value(contains(81, 67, 58)))
                .andExpect(jsonPath("$.elementos[0].afinidad.habilidades").value(40))
                .andExpect(jsonPath("$.elementos[0].afinidad.experiencia").value(12))
                .andExpect(jsonPath("$.elementos[0].afinidad.cercania").value(19))
                .andExpect(jsonPath("$.elementos[0].afinidad.gustos").value(10))
                .andExpect(jsonPath("$.elementos[0].choque").isEmpty())
                .andExpect(jsonPath("$.elementos[2].choque.tipo").value("CLASE"))
                .andExpect(jsonPath("$.elementos[2].choque.con").value("Programación Web"));
    }

    @Test
    void muestraLaOfertaComoLaPideElContrato() throws Exception {
        pedir(get("/recomendaciones/{id}", soporte))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.oferta.nombreNegocio").value("Librería El Portal"))
                .andExpect(jsonPath("$.oferta.barrio").value("La Floresta"))
                .andExpect(jsonPath("$.oferta.turno.tipo").value("SEMANAL"))
                .andExpect(jsonPath("$.oferta.turno.dia").value("LUNES"))
                .andExpect(jsonPath("$.oferta.turno.desde").value("14:00"))
                .andExpect(jsonPath("$.oferta.turno.fecha").doesNotExist())
                .andExpect(jsonPath("$.oferta.pagoMensualEstimado").value(60.0))
                .andExpect(jsonPath("$.afinidad.total").value(67));
    }

    @Test
    void elSectorMarcaLoCercanoPeroNuncaSaleEnLaRespuesta() throws Exception {
        ponerSector(dani, "Miraflores");

        pedir(get("/recomendaciones/{id}", paginas))
                .andExpect(jsonPath("$.cercaDeTuCasa").value(true))
                .andExpect(content().string(not(containsString("Miraflores"))))
                .andExpect(content().string(not(containsString("sector"))));
        pedir(get("/recomendaciones/{id}", soporte)).andExpect(jsonPath("$.cercaDeTuCasa").value(false));
    }

    @Test
    void sinSectorNadaEstaCercaDeCasa() throws Exception {
        pedir(get("/recomendaciones/{id}", paginas)).andExpect(jsonPath("$.cercaDeTuCasa").value(false));
    }

    @Test
    void filtraPorTextoPorLasQueCabenYPorCarrera() throws Exception {
        pedir(get("/recomendaciones").param("texto", "TECNICO"))
                .andExpect(jsonPath("$.elementos[*].oferta.id").value(contains((int) soporte)));
        pedir(get("/recomendaciones").param("soloCaben", "true"))
                .andExpect(jsonPath("$.total").value(2));
        crearOferta(crearNegocio("Estudio Luz", "La Gasca"),
                "Fotos para redes", "FOTO_Y_REDES", "JUEVES", "14:00", "16:00", "Fotografía");
        pedir(get("/recomendaciones")).andExpect(jsonPath("$.total").value(4));
        pedir(get("/recomendaciones").param("deMiCarrera", "true"))
                .andExpect(jsonPath("$.total").value(3));
    }

    @Test
    void guardaYQuitaAunqueSeRepita() throws Exception {
        pedir(put("/guardados/{id}", soporte)).andExpect(status().isNoContent());
        pedir(put("/guardados/{id}", soporte)).andExpect(status().isNoContent());
        pedir(get("/recomendaciones").param("soloGuardadas", "true"))
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.elementos[0].guardada").value(true));

        pedir(delete("/guardados/{id}", soporte)).andExpect(status().isNoContent());
        pedir(delete("/guardados/{id}", soporte)).andExpect(status().isNoContent());
        pedir(get("/recomendaciones").param("soloGuardadas", "true"))
                .andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void unaOfertaCerradaSaleDeLaLista() throws Exception {
        jdbcTemplate.update("UPDATE ofertas.oferta SET estado = 'CERRADA' WHERE id = ?", paginas);

        pedir(get("/recomendaciones")).andExpect(jsonPath("$.total").value(2));
    }

    @Test
    void avisaSiLaOfertaNoExiste() throws Exception {
        pedir(get("/recomendaciones/999999999"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.codigo").value("NO_EXISTE"));
        pedir(put("/guardados/999999999"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.codigo").value("NO_EXISTE"));
    }

    @Test
    void pideCompletarElPerfil() throws Exception {
        String sinPerfil = sesionDe(crearCuenta(Rol.ESTUDIANTE, "Sin Perfil"), Rol.ESTUDIANTE);

        mockMvc.perform(get("/recomendaciones").header("Authorization", sinPerfil))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("PERFIL_INCOMPLETO"));
    }

    @Test
    void soloEntranEstudiantesConSesion() throws Exception {
        mockMvc.perform(get("/recomendaciones"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.codigo").value("SIN_SESION"));
        String negocio = sesionDe(crearNegocio("Papelería Norte", "La Gasca"), Rol.EMPLEADOR);
        mockMvc.perform(get("/recomendaciones").header("Authorization", negocio))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.codigo").value("SIN_PERMISO"));
    }

    @Test
    void explicaQueParametroEstaMal() throws Exception {
        pedir(get("/recomendaciones").param("tamano", "51"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.campos[0].campo").value("tamano"))
                .andExpect(jsonPath("$.campos[0].mensaje").value("Debe estar entre 1 y 50"));
        pedir(get("/recomendaciones").param("pagina", "dos"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[0].campo").value("pagina"));
    }

    private ResultActions pedir(MockHttpServletRequestBuilder peticion) throws Exception {
        return mockMvc.perform(peticion.header("Authorization", sesion));
    }
}
