package ec.edu.uce.camello.cuentas;

import java.time.Instant;
import java.util.random.RandomGenerator;

import org.springframework.stereotype.Service;

import ec.edu.uce.camello.cuentas.correo.EnvioDeCorreo;
import ec.edu.uce.camello.cuentas.correo.MensajeDeCorreo;
import ec.edu.uce.camello.cuentas.dominio.ReglasDeCodigo;
import ec.edu.uce.camello.cuentas.seguridad.TokensDeSesion;

/** Genera un código de 4 números, anula los anteriores y lo envía al correo. */
@Service
public class EmisorDeCodigos {

    private static final String ASUNTO = "Tu código de ingreso a Camello";

    private final CodigoRepositorio codigos;
    private final EnvioDeCorreo correo;
    private final TokensDeSesion tokens;
    private final RandomGenerator azar;

    public EmisorDeCodigos(
            CodigoRepositorio codigos,
            EnvioDeCorreo correo,
            TokensDeSesion tokens,
            RandomGenerator azar) {
        this.codigos = codigos;
        this.correo = correo;
        this.tokens = tokens;
        this.azar = azar;
    }

    public void emitirYEnviar(long cuentaId, String correoDestino, Instant ahora) {
        codigos.invalidarVigentes(cuentaId, ahora);
        String codigo = ReglasDeCodigo.generar(azar);
        codigos.insertar(
                cuentaId,
                tokens.huellaDeCodigo(codigo),
                ahora,
                ReglasDeCodigo.venceDesde(ahora));
        correo.enviar(new MensajeDeCorreo(
                correoDestino,
                ASUNTO,
                "Tu código para entrar a Camello es " + codigo + ". Vence en 10 minutos."));
    }
}
