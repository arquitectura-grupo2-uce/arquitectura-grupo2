package ec.edu.uce.camello.cuentas.correo;

/** Entrega un correo. En local se usa la bandeja de prueba; luego puede cambiarse por SMTP. */
public interface EnvioDeCorreo {

    void enviar(MensajeDeCorreo mensaje);
}
