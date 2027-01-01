#!/bin/sh
set -eu

# Aplica la estructura de MongoDB a la base principal y a la de pruebas de cada módulo.
# Los archivos de estructura viven en HEX/src/main/resources/db/mongo y los escribe agy.

aplicar() {
  base="$1"
  usuario="$2"
  clave="$3"
  mongosh --quiet "mongodb://mongo:27017/$base" \
    --username "$usuario" --password "$clave" \
    --authenticationDatabase "$usuario" \
    /bases/mongo/aplicar-estructura.js
}

aplicar ofertas ofertas "$OFERTAS_BD_CLAVE"
aplicar ofertas_pruebas ofertas "$OFERTAS_BD_CLAVE"
aplicar emparejamiento emparejamiento "$EMPAREJAMIENTO_BD_CLAVE"
aplicar emparejamiento_pruebas emparejamiento "$EMPAREJAMIENTO_BD_CLAVE"
