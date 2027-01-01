#!/bin/sh
set -eu

# Crea los usuarios y las bases de PostgreSQL del proyecto (incluidas las de pruebas).
# Es idempotente: se puede ejecutar en cada arranque sin borrar ni pisar datos.
# Las claves llegan por variables de entorno; no se escriben en el archivo.

psql_admin() {
  PGPASSWORD="$POSTGRES_CLAVE_ADMIN" psql \
    --host postgres --username postgres --dbname postgres \
    --set ON_ERROR_STOP=1 --quiet --no-psqlrc "$@"
}

psql_admin \
  --set clave_cuentas="$CUENTAS_BD_CLAVE" \
  --set clave_postulaciones="$POSTULACIONES_BD_CLAVE" <<'SQL'
SELECT format('CREATE ROLE cuentas LOGIN PASSWORD %L', :'clave_cuentas')
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'cuentas') \gexec
SELECT format('ALTER ROLE cuentas WITH LOGIN PASSWORD %L', :'clave_cuentas') \gexec

SELECT format('CREATE ROLE postulaciones LOGIN PASSWORD %L', :'clave_postulaciones')
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'postulaciones') \gexec
SELECT format('ALTER ROLE postulaciones WITH LOGIN PASSWORD %L', :'clave_postulaciones') \gexec

SELECT 'CREATE DATABASE cuentas OWNER cuentas'
WHERE NOT EXISTS (SELECT 1 FROM pg_database WHERE datname = 'cuentas') \gexec
SELECT 'CREATE DATABASE cuentas_pruebas OWNER cuentas'
WHERE NOT EXISTS (SELECT 1 FROM pg_database WHERE datname = 'cuentas_pruebas') \gexec
SELECT 'CREATE DATABASE postulaciones OWNER postulaciones'
WHERE NOT EXISTS (SELECT 1 FROM pg_database WHERE datname = 'postulaciones') \gexec
SELECT 'CREATE DATABASE postulaciones_pruebas OWNER postulaciones'
WHERE NOT EXISTS (SELECT 1 FROM pg_database WHERE datname = 'postulaciones_pruebas') \gexec

-- Cada usuario solo puede entrar a las bases de su módulo.
REVOKE ALL ON DATABASE cuentas FROM PUBLIC;
REVOKE ALL ON DATABASE cuentas_pruebas FROM PUBLIC;
REVOKE ALL ON DATABASE postulaciones FROM PUBLIC;
REVOKE ALL ON DATABASE postulaciones_pruebas FROM PUBLIC;

GRANT ALL ON DATABASE cuentas TO cuentas;
GRANT ALL ON DATABASE cuentas_pruebas TO cuentas;
GRANT ALL ON DATABASE postulaciones TO postulaciones;
GRANT ALL ON DATABASE postulaciones_pruebas TO postulaciones;
SQL
