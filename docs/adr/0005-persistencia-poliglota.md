# 0005. Persistencia políglota en la arquitectura hexagonal

- **Estado:** Propuesta
- **Fecha:** 2027-01-01
- **Responsable:** Bruno Sampedro

## Contexto

La arquitectura hexagonal separa los módulos en puertos y adaptadores, y la tarjeta CAM-62 pide que cada módulo guarde sus datos en el motor que mejor le corresponde en lugar de compartir una sola base. El contrato de la API y los puntajes de afinidad no cambian: solo cambia dónde y cómo se guardan los datos.

Hay tres necesidades distintas en el mismo sistema:

- Cuentas, catálogos y postulaciones tienen datos relacionados, reglas de integridad y decisiones que deben ser atómicas dentro de un módulo (por ejemplo, aceptar una postulación, crear su trabajo, guardar su horario y su evento de salida).
- Ofertas y emparejamiento se leen y escriben como documentos completos por negocio o por estudiante, con listas anidadas y actualizaciones atómicas sobre un documento.
- Sesiones, códigos de ingreso y la lista de ofertas publicadas son datos temporales con vencimiento y accesos muy frecuentes; si se pierden, se regeneran.

### Escala esperada (ESTIMACIÓN no medida)

Son estimaciones de diseño, no mediciones de la aplicación:

| Momento | Personas | Activos al día (10 %) | Peticiones por persona | Peticiones por día | Promedio | Pico (10 veces el promedio) |
| --- | --- | --- | --- | --- | --- | --- |
| Inicio | 50 000 | 5 000 | 20 | 100 000 | ~1 petición/s | ~12 peticiones/s |
| Apogeo | 2 000 000 | 200 000 | 20 | 4 000 000 | ~46 peticiones/s | ~460 peticiones/s |

- El apogeo supone abrir el registro más allá de `@uce.edu.ec`.
- El promedio sale de dividir las peticiones del día entre 86 400 segundos; el pico es 10 veces ese promedio.
- No se afirma que esta solución sea más rápida que una sola PostgreSQL; la estimación solo dimensiona la conversación.

## Decisión

La arquitectura hexagonal usa tres motores, con una base independiente por módulo y credenciales propias. Cada usuario solo puede entrar a la base principal y a la de pruebas de su módulo.

| Módulo | Motor | Base principal / pruebas | Motivo |
| --- | --- | --- | --- |
| cuentas y catálogos | PostgreSQL 17 | `cuentas` / `cuentas_pruebas` | Hay integridad relacional fuerte: correos únicos, perfiles ligados a cuentas, clases, habilidades, elecciones, negocios y catálogos fijos que se consultan con joins. Las transacciones de cuentas y catálogos encajan con SQL. |
| postulaciones | PostgreSQL 17 (mismo contenedor, otra base y otro usuario) | `postulaciones` / `postulaciones_pruebas` | Aceptar, deshacer y terminar necesitan una transacción local con bloqueos por oferta y por estudiante, índice único de una aceptada por oferta, revisión de `horario_aceptado` y guardado del evento en `evento_saliente`. Todo eso vive en tablas relacionadas del mismo módulo. |
| ofertas | MongoDB 8 | `ofertas` / `ofertas_pruebas` | Una oferta es un documento que se lee y escribe completo: turno, habilidades y tareas van anidados, sin claves foráneas entre módulos. El validador `$jsonSchema`/`$expr` reproduce las reglas que antes estaban en `V4__crear_ofertas.sql`, y los índices cubren las consultas por negocio y por estado. |
| emparejamiento | MongoDB 8 (mismo contenedor, otra base y otro usuario) | `emparejamiento` / `emparejamiento_pruebas` | Un documento por estudiante reúne guardadas, bloques, experiencia y `trabajosContados`. Ocupar, liberar y sumar experiencia se resuelven con actualizaciones atómicas e idempotentes sobre ese documento. |
| sesiones y códigos, caché de ofertas | Redis 8 | 0 / 1 | Son datos efímeros con vencimiento: la sesión vence con el token de renovación, el código a los 10 minutos y la caché de ofertas publicadas a los 30 segundos. Las decisiones de leer y luego escribir se hacen atómicas con script Lua o comparar y cambiar. |

Los eventos entre módulos se guardan en la bandeja de salida (`evento_saliente` en la base `postulaciones`) dentro de la misma transacción local que el cambio de estado. Un publicador los entrega en orden de creación y reintenta si el destino falla; los consumidores ignoran eventos repetidos.

## Alternativas consideradas

| Alternativa | A favor | En contra |
| --- | --- | --- |
| **PostgreSQL para cuentas y catálogos, PostgreSQL para postulaciones, MongoDB para ofertas y emparejamiento, Redis para lo temporal** | Cada módulo usa lo que mejor le sirve; integridad donde hace falta, documentos y TTL donde aportan; adaptadores aislados en la hexagonal | Tres motores que operar; sin transacción común entre módulos; consistencia eventual |
| Una sola PostgreSQL para todo | Una sola transacción y un solo motor que operar; también soportaría la carga estimada (el pico es de unos cientos de peticiones por segundo) | No ejercita la persistencia políglota que pide CAM-62; mezcla en un mismo esquema datos relacionales, documentos y datos temporales con TTL |
| Neo4j | Grafo natural para habilidades, gustos y recomendaciones | El grafo de afinidad es pequeño y ya se calcula en el dominio; añadir un motor de grafos solo por eso aumenta la operación y el costo sin una consulta que lo necesite |
| Elasticsearch | Búsqueda de texto y facetas rápido a gran volumen | El contrato no pide búsqueda de texto libre; obliga a mantener un índice sincronizado y otro motor con respaldo y operación propios |
| MongoDB en Postulaciones | Documentos flexibles y un motor menos | Aceptar y deshacer necesitan bloqueos, restricciones únicas parciales y varias tablas relacionadas en una misma transacción; PostgreSQL lo expresa con `pg_advisory_xact_lock`, índices únicos y CHECK |
| Redis como base principal de Emparejamiento | Acceso en memoria muy rápido | Es un almacén temporal; sin consultas por campos ni persistencia pensada como fuente de verdad, se perderían bloques, guardadas y experiencia; solo se usa para datos efímeros |
| Motor de grafos o base de documentos para Cuentas | Modelo flexible | Perfiles, clases, catálogos y negocios tienen reglas e integridad que ya funcionan bien en tablas relacionales |

## Consecuencias

- No hay una transacción común entre módulos: un cambio que abarca Postulaciones, Emparejamiento y Ofertas se reparte en transacciones locales y se comunica con la bandeja de salida. La consistencia es eventual.
- Los consumidores deben tolerar eventos repetidos y atrasados: se apoyan en claves idempotentes (`trabajoId`, `trabajosContados`), en el orden por secuencia y en `horario_aceptado` como respaldo local mientras llega el evento.
- Mientras un evento de aceptación está pendiente, las recomendaciones pueden seguir mostrando una oferta que ya choca con un trabajo aceptado, porque Ofertas y Emparejamiento aún no se han enterado. Aceptar otra postulación no se ve afectado: la transacción que acepta revisa `horario_aceptado` en PostgreSQL y rechaza los choques aunque el evento siga pendiente.
- Hay más operación: tres motores, tres contenedores con volumen propio, respaldos y credenciales separadas por módulo. El compose de la hexagonal y su documentación hacen reproducible el arranque en otra computadora y en el CI.
- La comparación entre arquitecturas es menos pareja: la hexagonal usa tres motores y el monolito y el modular siguen con una sola PostgreSQL ([ADR 0004](0004-mismo-stack-backend.md)). Un resultado de rendimiento de la hexagonal mezcla el efecto de la arquitectura con el de la persistencia y no se puede atribuir solo a una cosa.
- El dominio y los casos de uso no importan Spring, JDBC, Mongo, Redis ni Jackson; el costo de cambiar de motor queda en un adaptador de salida.
- Hay que documentar las claves de Redis (no tiene esquema) y acordar que las bases de pruebas se usan sin datos de ejemplo.
