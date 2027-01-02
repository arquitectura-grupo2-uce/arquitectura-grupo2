# 0005. Hexagonal sobre una PostgreSQL con esquemas aislados, lista para migrar por módulo

- **Estado:** Propuesta
- **Fecha:** 2027-01-01
- **Responsable:** Bruno Sampedro

## Contexto

La arquitectura hexagonal separa los casos de uso y el dominio mediante puertos y adaptadores. Antes de esta decisión se exploró operar tres motores distintos en paralelo (PostgreSQL, MongoDB y Redis; ese prototipo queda en el commit `9c62a20` de la historia de este cambio). Sin embargo, operar tres motores en el arranque cotidiano y en las comparaciones introduce costo operativo y mezcla en las mediciones el efecto de la arquitectura con el efecto de cambiar de motor respecto a la monolítica y al monolito modular ([ADR 0004](0004-mismo-stack-backend.md)).

Al mismo tiempo, el código debe quedar preparado desde hoy para mover cualquier módulo a otra instancia de PostgreSQL o a otro motor cambiando solo su adaptador de salida y su configuración, sin tocar dominio, casos de uso, servicios ni controladores.

## Decisión

La arquitectura hexagonal corre sobre **una sola PostgreSQL 17**, pero dividida en **cuatro esquemas aislados** manejados como bases lógicas independientes:

| Módulo | Esquema | Migraciones | Qué guarda |
| --- | --- | --- | --- |
| `cuentas` y `catalogos` | `hexagonal_cuentas` | `db/cuentas/V1..V4` | Catálogos fijos, cuentas, perfiles, clases, rasgos, `codigo_ingreso` y `sesion` (sin llave foránea hacia `cuenta`, para migrar primero sesiones y códigos). |
| `ofertas` | `hexagonal_ofertas` | `db/ofertas/V1` | `oferta`, `oferta_habilidad` y `oferta_tarea`, sin llaves foráneas hacia `negocio` ni `categoria`. |
| `emparejamiento` | `hexagonal_emparejamiento` | `db/emparejamiento/V1` | `oferta_guardada`, `bloque_ocupado`, `experiencia` y `trabajo_contado` (idempotencia por trabajo terminado). |
| `postulaciones` | `hexagonal_postulaciones` | `db/postulaciones/V1..V2` | `postulacion`, `trabajo`, `calificacion`, `horario_aceptado` y `evento_saliente`. |

Reglas arquitectónicas que preservan la migración:

1. **Sin llaves foráneas, JOIN ni transacciones entre esquemas:** cada módulo tiene su propio `DataSource`, `JdbcTemplate`, `PlatformTransactionManager`, `TransactionTemplate` y `Flyway` en `ConfiguracionDeBasesRelacionales`, configurados mediante `camello.datos.<modulo>.{url,username,password}` y `camello.datos.prefijo-esquema` (`hexagonal_` en ejecución y `hexagonal_pruebas_` en pruebas, aplicado por código en el `HikariDataSource` y `Flyway`, sin depender de `currentSchema` en la URL). Una prueba contra `pg_constraint` falla si aparece cualquier llave foránea entre esquemas del conjunto activo.
2. **Puertos sin tecnología:** cada repositorio es una interfaz en su módulo y toda implementación `*Jdbc` vive en `adaptador.salida.persistencia`. Las operaciones que requieren atomicidad (`crear`, `cambiarFoto`, `consumirSiSirve`, `rotarSiValida`, perfiles, `sumarTerminado`) son un único método del puerto.
3. **Bandeja de salida conservada:** `postulaciones` sigue guardando `horario_aceptado` y `evento_saliente` en su propia transacción y entregando eventos (`POSTULACION_ACEPTADA`, `ELECCION_DESHECHA`, `TRABAJO_TERMINADO`) con reintentos en orden de creación, en lugar de regresar a transacciones compartidas entre módulos.
4. **Reglas de arquitectura en CI:** ArchUnit verifica que solo `adaptador.salida.persistencia` y `configuracion` importen JDBC, SQL o librerías de bases de datos, y que `catalogos`, `cuentas` y `ofertas` dependan de sus interfaces y nunca del adaptador `*Jdbc`.
5. **Contratos de prueba compartidos:** los adaptadores implementan suites `ContratoDe*Repositorio` escritas solo contra la interfaz del puerto (incluida concurrencia), de modo que un adaptador nuevo hereda las mismas garantías con una sola subclase.

## Por qué se conservan puertos, esquemas y bandeja de salida con una sola base

- **Comparación justa hoy:** monolítica, modular y hexagonal usan PostgreSQL 17, lo que permite medir la arquitectura sin sesgos de motor.
- **Migración real sin reescribir reglas:** mover un módulo a otra PostgreSQL solo cambia variables de entorno (`OFERTAS_BD_URL`, usuario y clave). Mover un módulo a otro motor solo agrega un adaptador de salida, su bean en `configuracion` y una subclase del contrato de pruebas. Si hubiéramos regresado a llaves foráneas o transacciones compartidas, migrar un módulo habría vuelto a exigir cambios en casos de uso y reglas de negocio.

## Alternativas consideradas

| Alternativa | A favor | En contra |
| --- | --- | --- |
| **Una PostgreSQL con 4 esquemas aislados, puertos limpios y bandeja de salida** | Comparación pareja entre arquitecturas; un solo contenedor en arranque; migración probada a otra base con solo configuración o un adaptador | Mantiene consistencia eventual en ofertas y bloques y 4 pools por proceso |
| Mantener tres motores activos desde ya (PostgreSQL, MongoDB, Redis) | Ejercita motores heterogéneos en cada ejecución | Complica arranque y CI, exige datos de ejemplo separados y distorsiona comparaciones entre arquitecturas |
| Volver a un único esquema `hexagonal` sin bandeja de salida | Menos clases y consistencia inmediata | Acopla tablas y transacciones entre módulos; cada migración futura obligaría a reescribir casos de uso |

## Consecuencias

- **Costo de consistencia eventual:** al aceptar o deshacer una postulación, `ofertas` (`CERRADA`/`PUBLICADA`) y `emparejamiento` (`bloque_ocupado`) pueden tardar un instante en reflejar el cambio mientras la bandeja de salida entrega el evento o lo reintenta. Para que esto no rompa la lógica, `postular` y `aceptar` deciden únicamente con `postulaciones.tieneAceptada` (no con `oferta.estaCerrada()`), `aceptar` valida choques contra `horario_aceptado` y `ReservarHorario.sigueCabiendo` revisa únicamente las clases del estudiante.
- **Pools pequeños:** al haber cuatro `HikariDataSource` por instancia de aplicación, `application.yaml` limita cada pool a 5 conexiones (3 en el perfil de pruebas) para no agotar `max_connections`.
- **Qué se dejó para después:**
  - Migrar `catalogos`, `cuentas` y `ofertas` al paquete `aplicacion` y `adaptador.entrada.web` (CAM-51).
  - Completar adaptadores en memoria para las pruebas unitarias sin base de datos (CAM-52 / PR #50).
  - Separar algún módulo a otro motor (por ejemplo Redis para sesiones/códigos o MongoDB para documentos) únicamente cuando existan mediciones reales que lo justifiquen.
