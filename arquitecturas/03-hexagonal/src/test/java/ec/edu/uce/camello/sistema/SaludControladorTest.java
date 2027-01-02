package ec.edu.uce.camello.sistema;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(SaludControlador.class)
class SaludControladorTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void indicaQueArquitecturaResponde() throws Exception {
        mockMvc.perform(get("/salud"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ARRIBA"))
                .andExpect(jsonPath("$.arquitectura").value("hexagonal"));
    }
}
