package ec.edu.uce.camello.cuentas.seguridad;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import ec.edu.uce.camello.dominio.cuentas.Rol;

/** Restringe una operación a las cuentas de los roles indicados. */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequiereRol {

    Rol[] value();
}
