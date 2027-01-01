package ec.edu.uce.camello.clientes;

import ec.edu.uce.camello.cuentas.HistorialDelNegocio;
import ec.edu.uce.camello.cuentas.Nota;
import ec.edu.uce.camello.cuentas.NotaDelNegocio;
import ec.edu.uce.camello.cuentas.NotasDeEstudiantes;

/** Lo que Cuentas pide a Postulaciones por HTTP. Nunca lee la base de Postulaciones. */
public interface PostulacionesRemotas extends NotasDeEstudiantes, HistorialDelNegocio {
}
