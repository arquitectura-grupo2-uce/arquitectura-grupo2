#!/bin/sh
set -eu

# Carga los datos de ejemplo solo en las bases principales.
# Las bases *_pruebas quedan vacías a propósito.

mongosh --quiet "mongodb://mongo:27017/ofertas" \
  --username ofertas --password "$OFERTAS_BD_CLAVE" \
  --authenticationDatabase ofertas \
  /datos/ofertas.js

mongosh --quiet "mongodb://mongo:27017/emparejamiento" \
  --username emparejamiento --password "$EMPAREJAMIENTO_BD_CLAVE" \
  --authenticationDatabase emparejamiento \
  /datos/emparejamiento.js
