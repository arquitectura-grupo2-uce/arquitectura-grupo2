package ec.edu.uce.camello.cuentas;

import com.fasterxml.jackson.annotation.JsonInclude;

/** Una clase del horario del estudiante tal como la pide el contrato; la materia que no tiene no se envía. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record Clase(String dia, String desde, String hasta, String materia) {
}
