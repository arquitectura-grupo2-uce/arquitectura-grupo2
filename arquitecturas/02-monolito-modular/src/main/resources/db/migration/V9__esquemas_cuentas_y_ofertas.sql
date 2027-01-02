CREATE SCHEMA IF NOT EXISTS cuentas;
CREATE SCHEMA IF NOT EXISTS ofertas;

ALTER TABLE cuenta SET SCHEMA cuentas;
ALTER TABLE estudiante SET SCHEMA cuentas;
ALTER TABLE estudiante_habilidad SET SCHEMA cuentas;
ALTER TABLE clase SET SCHEMA cuentas;
ALTER TABLE eleccion SET SCHEMA cuentas;
ALTER TABLE negocio SET SCHEMA cuentas;
ALTER TABLE negocio_rasgo SET SCHEMA cuentas;
ALTER TABLE codigo_ingreso SET SCHEMA cuentas;
ALTER TABLE sesion SET SCHEMA cuentas;

ALTER TABLE oferta SET SCHEMA ofertas;
ALTER TABLE oferta_habilidad SET SCHEMA ofertas;
ALTER TABLE oferta_tarea SET SCHEMA ofertas;
