package ec.edu.uce.camello.errores;

public enum CodigoDeError {

    DATOS_INVALIDOS(400, "Datos inválidos"),
    SIN_SESION(401, "Sin sesión"),
    CODIGO_INVALIDO(401, "Código inválido"),
    SIN_PERMISO(403, "Sin permiso"),
    NO_EXISTE(404, "No existe"),
    CUENTA_EXISTENTE(409, "Cuenta existente"),
    PERFIL_INCOMPLETO(409, "Perfil incompleto"),
    CHOCA_CON_HORARIO(409, "Choca con tu horario"),
    YA_POSTULASTE(409, "Ya postulaste"),
    OFERTA_CERRADA(409, "Oferta cerrada"),
    CAMBIO_NO_PERMITIDO(409, "Cambio no permitido"),
    TRABAJO_SIN_EMPEZAR(409, "Trabajo sin empezar"),
    YA_CALIFICASTE(409, "Ya calificaste"),
    ERROR_INTERNO(500, "Error interno"),
    SERVICIO_NO_DISPONIBLE(503, "Servicio no disponible");

    private final int estado;
    private final String titulo;

    CodigoDeError(int estado, String titulo) {
        this.estado = estado;
        this.titulo = titulo;
    }

    public int estado() {
        return estado;
    }

    public String titulo() {
        return titulo;
    }
}
