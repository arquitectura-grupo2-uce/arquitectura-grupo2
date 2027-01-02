package ec.edu.uce.camello.adaptador.salida.persistencia;

import org.springframework.beans.factory.annotation.Autowired;

import ec.edu.uce.camello.adaptador.salida.ContratoDeCodigoRepositorio;
import ec.edu.uce.camello.cuentas.CodigoRepositorio;
import ec.edu.uce.camello.dominio.cuentas.Rol;
import ec.edu.uce.pruebas.PruebaConDatos;

class CodigoRepositorioJdbcTest extends PruebaConDatos implements ContratoDeCodigoRepositorio {

    @Autowired
    private CodigoRepositorio repositorio;

    @Override
    public CodigoRepositorio repositorio() {
        return repositorio;
    }

    @Override
    public long crearCuenta() {
        return crearCuenta(Rol.ESTUDIANTE, "Estudiante de Prueba");
    }
}
