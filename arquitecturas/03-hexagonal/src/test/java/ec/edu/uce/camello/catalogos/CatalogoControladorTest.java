package ec.edu.uce.camello.catalogos;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest
@ActiveProfiles("test")
class CatalogoControladorTest {

    @Autowired
    private WebApplicationContext contexto;

    private MockMvc mockMvc;

    @BeforeEach
    void preparar() {
        mockMvc = MockMvcBuilders.webAppContextSetup(contexto).build();
    }

    @Test
    void devuelveLasCarrerasConSusHabilidades() throws Exception {
        mockMvc.perform(get("/catalogos"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.carreras.length()").value(8))
                .andExpect(jsonPath("$.carreras[0].nombre").value("Sistemas de Informaci\u00f3n"))
                .andExpect(jsonPath("$.carreras[0].habilidades.length()").value(5))
                .andExpect(jsonPath("$.carreras[0].habilidades[0]").value("Computadoras"))
                .andExpect(jsonPath("$.carreras[0].habilidades[1]").value("Redes"))
                .andExpect(jsonPath("$.carreras[0].habilidades[2]").value("P\u00e1ginas web"))
                .andExpect(jsonPath("$.carreras[0].habilidades[3]").value("Excel"))
                .andExpect(jsonPath("$.carreras[0].habilidades[4]").value("Bases de datos"))
                .andExpect(jsonPath("$.carreras[1].nombre").value("Pedagog\u00eda"))
                .andExpect(jsonPath("$.carreras[1].habilidades[0]").value("Dar clases"))
                .andExpect(jsonPath("$.carreras[2].nombre").value("Comunicaci\u00f3n"))
                .andExpect(jsonPath("$.carreras[2].habilidades[2]").value("Audio"))
                .andExpect(jsonPath("$.carreras[3].nombre").value("Computaci\u00f3n"))
                .andExpect(jsonPath("$.carreras[3].habilidades.length()").value(6))
                .andExpect(jsonPath("$.carreras[3].habilidades[0]").value("Computadoras"))
                .andExpect(jsonPath("$.carreras[3].habilidades[4]").value("Programaci\u00f3n"))
                .andExpect(jsonPath("$.carreras[3].habilidades[5]").value("Redes"))
                .andExpect(jsonPath("$.carreras[4].nombre").value("Contabilidad y Auditor\u00eda"))
                .andExpect(jsonPath("$.carreras[4].habilidades[0]").value("Facturaci\u00f3n"))
                .andExpect(jsonPath("$.carreras[4].habilidades[2]").value("Cuentas"))
                .andExpect(jsonPath("$.carreras[5].nombre").value("Administraci\u00f3n"))
                .andExpect(jsonPath("$.carreras[5].habilidades[3]").value("Atenci\u00f3n al p\u00fablico"))
                .andExpect(jsonPath("$.carreras[6].nombre").value("Enfermer\u00eda"))
                .andExpect(jsonPath("$.carreras[6].habilidades[3]").value("Primeros auxilios"))
                .andExpect(jsonPath("$.carreras[6].habilidades[4]").value("Orden de fichas"))
                .andExpect(jsonPath("$.carreras[7].nombre").value("Otra carrera"))
                .andExpect(jsonPath("$.carreras[7].habilidades[3]").value("Ense\u00f1ar"));
    }

    @Test
    void devuelveCategoriasGustosBarriosYTiposDeNegocio() throws Exception {
        mockMvc.perform(get("/catalogos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categorias.length()").value(9))
                .andExpect(jsonPath("$.categorias[0].codigo").value("SOPORTE_TECNICO"))
                .andExpect(jsonPath("$.categorias[0].nombre").value("Soporte t\u00e9cnico"))
                .andExpect(jsonPath("$.categorias[0].gusto").value("ARREGLAR"))
                .andExpect(jsonPath("$.categorias[8].codigo").value("ATENCION_AL_PUBLICO"))
                .andExpect(jsonPath("$.categorias[8].nombre").value("Atenci\u00f3n al p\u00fablico"))
                .andExpect(jsonPath("$.categorias[8].gusto").value("ATENDER"))
                .andExpect(jsonPath("$.gustos.length()").value(5))
                .andExpect(jsonPath("$.gustos[0].codigo").value("ARREGLAR"))
                .andExpect(jsonPath("$.gustos[0].aparicionesEnElJuego").value(3))
                .andExpect(jsonPath("$.gustos[3].codigo").value("ORGANIZAR"))
                .andExpect(jsonPath("$.gustos[3].aparicionesEnElJuego").value(3))
                .andExpect(jsonPath("$.barrios.length()").value(21))
                .andExpect(jsonPath("$.barrios[0].nombre").value("La Gasca"))
                .andExpect(jsonPath("$.barrios[0].latitud").value(-0.192))
                .andExpect(jsonPath("$.barrios[0].longitud").value(-78.501))
                .andExpect(jsonPath("$.barrios[0].kmDesdeUce").value(0.8))
                .andExpect(jsonPath("$.barrios[2].nombre").value("La Floresta"))
                .andExpect(jsonPath("$.barrios[2].kmDesdeUce").value(3.1))
                .andExpect(jsonPath("$.barrios[3].nombre").value("Santa Clara"))
                .andExpect(jsonPath("$.barrios[3].kmDesdeUce").value(0.79))
                .andExpect(jsonPath("$.barrios[20].nombre").value("Gonz\u00e1lez Su\u00e1rez"))
                .andExpect(jsonPath("$.barrios[20].kmDesdeUce").value(2.8))
                .andExpect(jsonPath("$.tiposDeNegocio.length()").value(9))
                .andExpect(jsonPath("$.tiposDeNegocio[0]").value("Librer\u00eda"))
                .andExpect(jsonPath("$.tiposDeNegocio[1]").value("Cafeter\u00eda"))
                .andExpect(jsonPath("$.tiposDeNegocio[2]").value("Minimarket"))
                .andExpect(jsonPath("$.tiposDeNegocio[3]").value("Academia"))
                .andExpect(jsonPath("$.tiposDeNegocio[4]").value("Consultorio"))
                .andExpect(jsonPath("$.tiposDeNegocio[5]").value("Farmacia"))
                .andExpect(jsonPath("$.tiposDeNegocio[6]").value("Oficina"))
                .andExpect(jsonPath("$.tiposDeNegocio[7]").value("Taller"))
                .andExpect(jsonPath("$.tiposDeNegocio[8]").value("Otro"));
    }
}
