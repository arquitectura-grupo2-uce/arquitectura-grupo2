package ec.edu.uce.camello.cuentas;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import ec.edu.uce.camello.dominio.cuentas.Rol;
import ec.edu.uce.camello.cuentas.seguridad.RequiereRol;
import ec.edu.uce.camello.cuentas.seguridad.SesionAutenticada;

@RestController
public class EstudianteControlador {

    private final EstudianteServicio estudiantes;

    public EstudianteControlador(EstudianteServicio estudiantes) {
        this.estudiantes = estudiantes;
    }

    @GetMapping("/estudiantes/yo")
    @RequiereRol(Rol.ESTUDIANTE)
    public Estudiante verMiPerfil(SesionAutenticada sesion) {
        return estudiantes.verMiPerfil(sesion.cuentaId());
    }

    @PutMapping("/estudiantes/yo")
    @RequiereRol(Rol.ESTUDIANTE)
    public Estudiante guardarMiPerfil(
            SesionAutenticada sesion,
            @RequestBody EstudianteEditable datos) {
        return estudiantes.guardarMiPerfil(sesion.cuentaId(), datos);
    }
}
