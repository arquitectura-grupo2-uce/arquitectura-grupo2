package ec.edu.uce.camello.adaptador.salida.persistencia;

import org.springframework.beans.factory.annotation.Autowired;

import ec.edu.uce.camello.adaptador.salida.ContratoDePostulacionRepositorio;
import ec.edu.uce.camello.aplicacion.postulaciones.puerto.salida.PostulacionRepositorio;
import ec.edu.uce.camello.dominio.cuentas.Rol;
import ec.edu.uce.pruebas.PruebaConDatos;

class PostulacionRepositorioJdbcTest extends PruebaConDatos implements ContratoDePostulacionRepositorio {

    @Autowired
    private PostulacionRepositorio repositorio;

    @Override
    public PostulacionRepositorio repositorio() {
        return repositorio;
    }

    @Override
    public long crearEstudiante() {
        return crearCuenta(Rol.ESTUDIANTE, "Estudiante de Prueba");
    }

    @Override
    public long crearOferta() {
        long negocio = crearNegocio("Librería de Prueba", "La Gasca");
        return crearOferta(negocio, "Soporte técnico", "SOPORTE_TECNICO", "LUNES", "10:00", "12:00", "Computadoras");
    }
}
