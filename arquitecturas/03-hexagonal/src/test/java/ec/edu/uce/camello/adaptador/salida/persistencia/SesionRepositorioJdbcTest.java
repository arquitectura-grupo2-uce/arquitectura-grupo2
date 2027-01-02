package ec.edu.uce.camello.adaptador.salida.persistencia;

import org.springframework.beans.factory.annotation.Autowired;

import ec.edu.uce.camello.adaptador.salida.ContratoDeSesionRepositorio;
import ec.edu.uce.camello.cuentas.SesionRepositorio;
import ec.edu.uce.camello.dominio.cuentas.Rol;
import ec.edu.uce.pruebas.PruebaConDatos;

class SesionRepositorioJdbcTest extends PruebaConDatos implements ContratoDeSesionRepositorio {

    @Autowired
    private SesionRepositorio repositorio;

    @Override
    public SesionRepositorio repositorio() {
        return repositorio;
    }

    @Override
    public long crearCuenta() {
        return crearCuenta(Rol.ESTUDIANTE, "Estudiante de Prueba");
    }
}
