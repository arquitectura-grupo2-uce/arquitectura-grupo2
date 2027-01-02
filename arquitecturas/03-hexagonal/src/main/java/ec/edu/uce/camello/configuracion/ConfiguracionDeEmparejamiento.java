package ec.edu.uce.camello.configuracion;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import ec.edu.uce.camello.aplicacion.emparejamiento.EmparejamientoServicio;
import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.ConsultaDeCatalogos;
import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.ConsultaDeCuentas;
import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.ConsultaDeOfertas;
import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.ExperienciaRepositorio;
import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.GuardadosRepositorio;
import ec.edu.uce.camello.aplicacion.emparejamiento.puerto.salida.OcupacionRepositorio;

@Configuration
public class ConfiguracionDeEmparejamiento {

    @Bean
    public EmparejamientoServicio emparejamientoServicio(
            ConsultaDeOfertas ofertas,
            ConsultaDeCuentas cuentas,
            ConsultaDeCatalogos catalogos,
            OcupacionRepositorio ocupaciones,
            ExperienciaRepositorio experiencia,
            GuardadosRepositorio guardados) {
        return new EmparejamientoServicio(
                ofertas, cuentas, catalogos, ocupaciones, experiencia, guardados);
    }
}
