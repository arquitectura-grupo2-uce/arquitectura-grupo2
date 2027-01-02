package ec.edu.uce.camello.configuracion;

import java.time.Clock;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import ec.edu.uce.camello.aplicacion.comun.puerto.salida.Transaccion;

import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.entrada.ConsultarRecomendaciones;
import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.entrada.ReservarHorario;
import ec.edu.uce.camello.aplicacion.postulaciones.CalificacionServicio;
import ec.edu.uce.camello.aplicacion.postulaciones.PostulacionServicio;
import ec.edu.uce.camello.aplicacion.postulaciones.TrabajoServicio;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.BandejaDeSalida;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.CalificacionRepositorio;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.ConsultaDeParticipantes;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.GestionDeOfertas;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.HorarioAceptadoRepositorio;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.NotaRepositorio;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.PostulacionRepositorio;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.TrabajoRepositorio;

@Configuration
public class ConfiguracionDePostulaciones {

    @Bean
    public PostulacionServicio postulacionServicio(
            PostulacionRepositorio postulaciones,
            TrabajoRepositorio trabajos,
            HorarioAceptadoRepositorio horariosAceptados,
            BandejaDeSalida bandeja,
            NotaRepositorio notas,
            GestionDeOfertas ofertas,
            ConsultarRecomendaciones recomendaciones,
            ReservarHorario horario,
            ConsultaDeParticipantes participantes,
            @Qualifier("transaccionDePostulaciones") Transaccion transacciones) {
        return new PostulacionServicio(
                postulaciones, trabajos, horariosAceptados, bandeja, notas, ofertas,
                recomendaciones, horario, participantes, transacciones);
    }

    @Bean
    public TrabajoServicio trabajoServicio(
            TrabajoRepositorio trabajos,
            HorarioAceptadoRepositorio horariosAceptados,
            BandejaDeSalida bandeja,
            CalificacionRepositorio calificaciones,
            GestionDeOfertas ofertas,
            ConsultaDeParticipantes participantes,
            @Qualifier("transaccionDePostulaciones") Transaccion transacciones,
            Clock reloj) {
        return new TrabajoServicio(
                trabajos, horariosAceptados, bandeja, calificaciones, ofertas,
                participantes, transacciones, reloj);
    }

    @Bean
    public CalificacionServicio calificacionServicio(
            CalificacionRepositorio calificaciones,
            TrabajoRepositorio trabajos,
            NotaRepositorio notas,
            GestionDeOfertas ofertas,
            ConsultaDeParticipantes participantes,
            @Qualifier("transaccionDePostulaciones") Transaccion transacciones,
            Clock reloj) {
        return new CalificacionServicio(
                calificaciones, trabajos, notas, ofertas, participantes, transacciones, reloj);
    }
}
