# Hexagonal (puertos y adaptadores)

- **Estado:** Confirmada
- **Responsable:** Bruno
- **Puerto local:** 8083

## La idea

El dominio queda en el centro y no depende de nada externo. Se comunica con el mundo a través de **puertos** (interfaces) que implementan **adaptadores**: web, base de datos, correo, almacenamiento de fotos y puentes temporales hacia módulos heredados.

## Reglas que debe cumplir

- `dominio` no importa Spring, JDBC ni ninguna librería de persistencia o web.
- Los casos de uso viven en `aplicacion` y solo usan puertos de entrada y de salida.
- Los adaptadores (`adaptador.entrada` y `adaptador.salida`) dependen de puertos en `aplicacion` (o interfaces de repositorio en los módulos aún por convertir) y de `dominio`, nunca al revés.
- Solo `adaptador.salida.persistencia` y `configuracion` conocen JDBC, SQL y Flyway.
- `catalogos`, `cuentas` y `ofertas` dependen de interfaces de repositorio, nunca de las clases `*Jdbc`.
- No hay llaves foráneas, `JOIN` ni transacciones entre esquemas distintos.
- Las reglas de dependencia se verifican con ArchUnit (`DireccionDeDependenciasTest`) y las de aislamiento entre esquemas con `MigracionesTest` en el CI.

## Estado de avance

- **CAM-50:** base en el puerto `8083`. Convirtió `emparejamiento` y `postulaciones` a puertos y adaptadores con `dominio`, `aplicacion`, `adaptador.entrada.web`, `adaptador.salida.persistencia` y puentes temporales en `adaptador.entrada.heredado` y `adaptador.salida.heredado`.
- **CAM-53:** entorno con Docker Compose (`base-datos`, `correo`, `backend`, `web`), validación ArchUnit y [pruebas de aceptación](../../compartido/pruebas-aceptacion/) en CI contra el puerto `8083`.
- **CAM-62:** usa una sola PostgreSQL 17 dividida en cuatro esquemas aislados (`hexagonal_cuentas`, `hexagonal_ofertas`, `hexagonal_emparejamiento` y `hexagonal_postulaciones`), cada uno con su `DataSource`, `JdbcTemplate`, `PlatformTransactionManager`, `TransactionTemplate` y Flyway propios, y todos los repositorios detrás de interfaces sin tipos de tecnología ni transacciones compartidas entre módulos (ver [ADR 0005](../../docs/adr/0005-hexagonal-postgresql-lista-para-migrar.md)).
- **Pendiente (CAM-51):** mover `catalogos`, `cuentas` y `ofertas` al enfoque hexagonal completo y retirar `adaptador.salida.heredado` y `adaptador.entrada.heredado`.
- **Pendiente (CAM-52):** completar adaptadores en memoria para probar casos de uso sin base de datos y selector en la web.

## Paquetes

| Paquete (`ec.edu.uce.camello.*`) | Qué contiene |
| --- | --- |
| `dominio.*` | Modelos, reglas de negocio y errores del dominio sin dependencias externas. |
| `aplicacion.comun.puerto.salida` | Puerto compartido `Transaccion` para unidades de trabajo dentro de un módulo. |
| `aplicacion.emparejamiento`, `aplicacion.postulaciones` | Casos de uso y puertos de entrada/salida de los módulos ya convertidos. |
| `adaptador.entrada.web` | `RecomendacionControlador`, `PostulacionControlador`, `TrabajoControlador`, DTOs, mixins y `ManejadorDeErrores`. |
| `adaptador.entrada.heredado` | `HistorialDelNegocioAdaptador` y `NotasDeEstudiantesAdaptador` para que `cuentas` consulte notas vía `ConsultarNotas`. |
| `adaptador.salida.persistencia` | Todos los adaptadores `*Jdbc` de los 4 módulos (`CatalogoRepositorioJdbc`, `CuentaRepositorioJdbc`, `EstudianteRepositorioJdbc`, `NegocioRepositorioJdbc`, `ConsultaDeCuentasRepositorioJdbc`, `CodigoRepositorioJdbc`, `SesionRepositorioJdbc`, `OfertaRepositorioJdbc`, `GuardadosRepositorioJdbc`, `OcupacionRepositorioJdbc`, `ExperienciaRepositorioJdbc`, repositorios de `postulaciones`), `BandejaDeSalidaJdbc` y `TransaccionSpring`. |
| `adaptador.salida.heredado` | Adaptadores puente temporales hacia `catalogos`, `cuentas` y `ofertas`. |
| `configuracion` | `ConfiguracionDeBasesRelacionales` (4 pools, gestores y Flyway por módulo), `ConfiguracionDeEmparejamiento` y `ConfiguracionDePostulaciones`. |
| `catalogos`, `cuentas`, `ofertas` | Módulos pendientes de CAM-51; sus servicios hablan solo con interfaces de repositorio sin `@Transactional` ni excepciones JDBC. |
| `sistema` | `SaludControlador` y `Salud` (`/v1/salud`, responde `"hexagonal"`). |

## Esquemas en PostgreSQL 17

| Módulo | Esquema | Migraciones | Contenido |
| --- | --- | --- | --- |
| `cuentas` y `catalogos` | `hexagonal_cuentas` | `src/main/resources/db/cuentas/V1..V4` | Catálogos fijos, cuentas, perfiles, clases, rasgos, `codigo_ingreso` y `sesion` (sin FK hacia `cuenta`). |
| `ofertas` | `hexagonal_ofertas` | `src/main/resources/db/ofertas/V1` | `oferta`, `oferta_habilidad` y `oferta_tarea`, sin FK hacia `negocio` ni `categoria`. |
| `emparejamiento` | `hexagonal_emparejamiento` | `src/main/resources/db/emparejamiento/V1` | `oferta_guardada`, `bloque_ocupado`, `experiencia` y `trabajo_contado` (control idempotente). |
| `postulaciones` | `hexagonal_postulaciones` | `src/main/resources/db/postulaciones/V1..V2` | `postulacion`, `trabajo`, `calificacion`, `calificacion_etiqueta`, `horario_aceptado` y `evento_saliente`. |

Cada esquema se crea y migra automáticamente al arrancar con su instancia independiente de Flyway y un pool pequeño (`maximum-pool-size: 5` en ejecución, `3` en pruebas) definido en `application.yaml` y `application-test.yaml`. El nombre del esquema lo arma el código con `camello.datos.prefijo-esquema` (`hexagonal_` en ejecución y `hexagonal_pruebas_` fijo en pruebas), tanto en `HikariDataSource` como en `Flyway`, por lo que las pruebas usan esquemas propios y nunca limpian los datos reales ni de ejemplo aunque corran contra la misma PostgreSQL del compose.

## Cómo cambiar la base de un módulo

Todo módulo puede moverse sin tocar `dominio`, `aplicacion`, servicios ni controladores:

### Caso A: mover un módulo a otra PostgreSQL (solo variables de entorno)

1. Levanta la segunda instancia de PostgreSQL con su base y usuario listos.
2. Configura las variables de entorno del módulo en `compose.yaml`, `.env` o el proceso:
   - `cuentas`: `CUENTAS_BD_URL`, `CUENTAS_BD_USUARIO`, `CUENTAS_BD_CLAVE`
   - `ofertas`: `OFERTAS_BD_URL`, `OFERTAS_BD_USUARIO`, `OFERTAS_BD_CLAVE`
   - `emparejamiento`: `EMPAREJAMIENTO_BD_URL`, `EMPAREJAMIENTO_BD_USUARIO`, `EMPAREJAMIENTO_BD_CLAVE`
   - `postulaciones`: `POSTULACIONES_BD_URL`, `POSTULACIONES_BD_USUARIO`, `POSTULACIONES_BD_CLAVE`
   Ejemplo para mover `ofertas` (el esquema `hexagonal_ofertas` lo fija `ConfiguracionDeBasesRelacionales` con `camello.datos.prefijo-esquema`):
   ```text
   OFERTAS_BD_URL=jdbc:postgresql://otra-pg:5432/ofertas
   OFERTAS_BD_USUARIO=ofertas
   OFERTAS_BD_CLAVE=tu-clave
   ```
3. Al arrancar, `ConfiguracionDeBasesRelacionales` conecta ese módulo a la nueva URL y Flyway crea y migra el esquema en esa base automáticamente.

### Caso B: cambiar un módulo a otro motor (adaptador + bean + contrato de pruebas)

1. **Adaptador de salida:** implementa la interfaz del puerto (por ejemplo `OfertaRepositorio`, `SesionRepositorio`, `CodigoRepositorio`, `GuardadosRepositorio`, `OcupacionRepositorio` o `ExperienciaRepositorio`) dentro de `src/main/java/ec/edu/uce/camello/adaptador/salida/persistencia/`. Si el módulo usa `Transaccion` o atomicidad (por ejemplo `cambiarFoto`, `rotarSiValida`, `consumirSiSirve`, `sumarTerminado`), resuélvela dentro del adaptador.
2. **Dependencia y configuración:** agrega las propiedades del nuevo motor en `src/main/resources/application.yaml` (y `src/test/resources/application-test.yaml`), su clase `@Configuration` en `src/main/java/ec/edu/uce/camello/configuracion/`, y expón el nuevo adaptador como bean principal o mediante perfil en lugar del `*Jdbc` anterior (quitando el `DataSource` y `Flyway` del módulo en `ConfiguracionDeBasesRelacionales` si ya no usa PostgreSQL).
3. **Prueba de contrato:** en `src/test/java/ec/edu/uce/camello/adaptador/salida/persistencia/`, crea una subclase `*Test extends PruebaConDatos implements ContratoDe<Puerto>Repositorio` (por ejemplo `ContratoDeOfertaRepositorio`, `ContratoDeSesionRepositorio`, `ContratoDeCodigoRepositorio`, `ContratoDeGuardadosRepositorio`, `ContratoDeOcupacionRepositorio`, `ContratoDeExperienciaRepositorio`) para verificar el mismo comportamiento funcional y de concurrencia sin reescribir las pruebas.
4. **Verificación:** ejecuta `DireccionDeDependenciasTest` y toda la suite para confirmar que dominio, aplicación y servicios siguen limpios de infraestructura.

En el commit `9c62a20` de la historia de este PR se conserva un ejemplo completo que implementa estos mismos puertos sobre otros motores.

## Bandeja de salida

En `hexagonal_postulaciones` viven `horario_aceptado` y `evento_saliente`.

- Al **aceptar** una postulación, dentro de la transacción de `postulaciones`, se toman candados `pg_advisory_xact_lock` por oferta y estudiante, se valida con `postulaciones.tieneAceptada` y `horario_aceptado`, se crea el trabajo y se registra `POSTULACION_ACEPTADA` en `evento_saliente`.
- **Deshacer** (`ELECCION_DESHECHA`) y **terminar** (`TRABAJO_TERMINADO`) registran su evento en la misma transacción. Si el aviso aún está pendiente tras deshacer, `postular` y `aceptar` siguen decidiendo por `postulaciones.tieneAceptada` (no por el estado rezagado de `oferta`), y `ReservarHorario.sigueCabiendo` revisa solo las clases del estudiante porque los trabajos aceptados ya se validan contra `horario_aceptado`.
- Al confirmar la transacción se intenta entregar el evento de inmediato; si falla, la petición no falla y un `@Scheduled` reintenta en orden por `id` sin frenar otras ofertas.

## Cómo levantar todo con Docker Compose

Necesitas Docker Desktop encendido. Desde `arquitecturas/03-hexagonal`:

```powershell
docker compose up -d --build --wait
```

- Funciona desde un clon nuevo sin crear `.env`: `compose.yaml` trae valores locales por defecto iguales a `.env.example`. Para personalizar puertos, claves o el secreto, copia `.env.example` a `.env`.
- Servicios levantados:
  - **Web:** <http://localhost:5173>
  - **Backend:** <http://localhost:8083/v1/salud>
  - **PostgreSQL 17:** `127.0.0.1:5435` (base `camello`, usuario `camello`, cuatro esquemas `hexagonal_*`)
  - **Correo de prueba:** `docker compose logs -f correo`
- Para detener y borrar solo los contenedores y volúmenes de este compose: `docker compose down -v --remove-orphans`.

### Datos de ejemplo

Con el compose levantado, carga los datos de ejemplo desde la raíz del repositorio (puedes repetir el comando sin duplicar datos):

```powershell
docker compose -f arquitecturas/03-hexagonal/compose.yaml cp datos/datos-ejemplo.sql base-datos:/tmp/datos-ejemplo.sql
docker compose -f arquitecturas/03-hexagonal/compose.yaml cp arquitecturas/03-hexagonal/cargar-horario-aceptado.sql base-datos:/tmp/cargar-horario-aceptado.sql
docker compose -f arquitecturas/03-hexagonal/compose.yaml exec -T base-datos psql -U camello -d camello -v ON_ERROR_STOP=1 -c "SET search_path TO hexagonal_cuentas, hexagonal_ofertas, hexagonal_emparejamiento, hexagonal_postulaciones;" -f /tmp/datos-ejemplo.sql -f /tmp/cargar-horario-aceptado.sql
```

## Cómo probar la aplicación

### Pruebas unitarias, de integración y de arquitectura

Con un PostgreSQL 17 disponible en el puerto configurado (`BD_HOST`, `BD_PUERTO`, `BD_NOMBRE`, `BD_USUARIO`, `BD_CLAVE` y `CUENTAS_SECRETO`); si usas la base del compose no borra los esquemas `hexagonal_*` porque `application-test.yaml` fija `camello.datos.prefijo-esquema=hexagonal_pruebas_`:

```powershell
docker compose up -d --wait base-datos
$env:BD_HOST = 'localhost'
$env:BD_PUERTO = '5435'
$env:BD_NOMBRE = 'camello'
$env:BD_USUARIO = 'camello'
$env:BD_CLAVE = 'cambia-esta-clave'
$env:CUENTAS_SECRETO = 'cambia-este-secreto-local-de-32-bytes-o-mas'
.\mvnw.cmd -B test
```

En macOS/Linux usa `./mvnw -B test`.

### Pruebas de aceptación contra los contenedores

Con el compose levantado desde la raíz del repositorio:

```powershell
$env:API_URL = 'http://localhost:8083/v1'
$env:CORREO_DOCKER_CONTENEDOR = 'camello-hexagonal-correo-1'
node --test compartido/pruebas-aceptacion/aceptacion.test.mjs
```

## Diagrama de bajo nivel

Está en [diagrama-bajo-nivel.md](diagrama-bajo-nivel.md).

## Definición de sincronizada

Esta arquitectura está sincronizada cuando pasa el 100 % de las [pruebas de aceptación](../../compartido/pruebas-aceptacion/).
