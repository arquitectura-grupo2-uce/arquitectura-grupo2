package ec.edu.uce.camello.errores;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import ec.edu.uce.camello.adaptador.entrada.web.ManejadorDeErrores;
import ec.edu.uce.camello.dominio.errores.CodigoDeError;
import ec.edu.uce.camello.dominio.errores.ErrorDeNegocio;

class ManejadorDeErroresTest {

    private MockMvc mockMvc;

    @BeforeEach
    void preparar() {
        mockMvc = MockMvcBuilders.standaloneSetup(new ControladorDePrueba())
                .setControllerAdvice(new ManejadorDeErrores())
                .build();
    }

    @Test
    void unErrorDeNegocioRespondeSuCodigo() throws Exception {
        mockMvc.perform(get("/choque"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("about:blank"))
                .andExpect(jsonPath("$.title").value("Choca con tu horario"))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.detail").value("Choca con Programación Web."))
                .andExpect(jsonPath("$.codigo").value("CHOCA_CON_HORARIO"));
    }

    @Test
    void unDatoInvalidoIndicaElCampo() throws Exception {
        mockMvc.perform(post("/datos").contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.campos[0].campo").value("nombre"))
                .andExpect(jsonPath("$.campos[0].mensaje").value("Escribe tu nombre"));
    }

    @Test
    void unErrorInesperadoNoMuestraElDetalleInterno() throws Exception {
        mockMvc.perform(get("/inesperado"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.type").value("about:blank"))
                .andExpect(jsonPath("$.title").value("Error interno"))
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.detail").value("Algo salió mal. Inténtalo otra vez."))
                .andExpect(jsonPath("$.codigo").value("ERROR_INTERNO"));
    }

    @Test
    void unMetodoNoPermitidoSigueRespondiendo405() throws Exception {
        mockMvc.perform(post("/inesperado"))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void unFormatoNoPermitidoSigueRespondiendo415() throws Exception {
        mockMvc.perform(post("/datos").contentType(MediaType.TEXT_PLAIN).content("hola"))
                .andExpect(status().isUnsupportedMediaType());
    }

    @RestController
    static class ControladorDePrueba {

        @GetMapping("/choque")
        void chocar() {
            throw new ErrorDeNegocio(CodigoDeError.CHOCA_CON_HORARIO, "Choca con Programación Web.");
        }

        @GetMapping("/inesperado")
        void fallar() {
            throw new IllegalStateException("Clave de la base: no debe salir");
        }

        @PostMapping("/datos")
        void recibir(@Valid @RequestBody Datos datos) {
        }
    }

    record Datos(@NotBlank(message = "Escribe tu nombre") String nombre) {
    }
}
