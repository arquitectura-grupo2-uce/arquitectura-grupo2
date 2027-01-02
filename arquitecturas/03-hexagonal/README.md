# Hexagonal (puertos y adaptadores)

- **Estado:** Confirmada
- **Responsable:** Bruno
- **Puerto local:** 8083

## La idea

El dominio queda en el centro y no depende de nada externo. Se comunica con el mundo a través de **puertos** (interfaces) que implementan **adaptadores**: web, base de datos, correo, almacenamiento de fotos y puentes temporales hacia módulos heredados.

## Reglas que debe cumplir

- `dominio` no importa Spring, ni JDBC, ni nada de infraestructura.
- Los casos de uso viven en `aplicacion` y solo usan puertos de entrada y de salida.
- Los adaptadores (`adaptador.entrada` y `adaptador.salida`) dependen de `aplicacion` y `dominio`, nunca al revés.
- Las clases de aplicación no llevan `@Service`; se conectan como `@Bean` desde `configuracion`.
- Las reglas de dependencia se verifican con ArchUnit en el CI (CAM-53).

## Estado de avance

- **CAM-50:** base en el puerto `8083` (en CAM-50 usaba un solo esquema `hexagonal` en PostgreSQL). Se convirtieron a hexagonal `emparejamiento` y `postulaciones` con sus modelos en `dominio`, casos de uso y puertos en `aplicacion`, controladores en `adaptador.entrada.web`, repositorios JDBC en `adaptador.salida.persistencia`, adaptadores puente en `adaptador.entrada.heredado` y `adaptador.salida.heredado`, y cableado `@Bean` en `configuracion`.
- **CAM-62:** persistencia políglota. `cuentas` (con `catalogos`) y `postulaciones` viven en PostgreSQL 17, cada una en su base y con su usuario; `ofertas` y `emparejamiento` viven en MongoDB 8; las sesiones, los códigos de ingreso y la caché de ofertas publicadas viven en Redis 8. La bandeja de salida (`evento_saliente`) y `horario_aceptado` están en la base `postulaciones`. El detalle de la decisión está en el [ADR 0005](../../docs/adr/0005-persistencia-poliglota.md).
- **CAM-53:** la base, el backend y la web se levantan juntos con Docker Compose; la prueba de arquitectura `DireccionDeDependenciasTest` (ArchUnit) se ejecuta en el CI junto con las [pruebas de aceptación](../../compartido/pruebas-aceptacion/) contra el puerto `8083`.
- **Pendiente (CAM-51):** migrar `catalogos`, `cuentas` y `ofertas` al enfoque hexagonal y reemplazar los adaptadores heredados.
- **Pendiente (CAM-52):** adaptadores en memoria para probar los casos de uso sin base de datos y elegir la hexagonal desde la web.

## Paquetes

### Convertidos a hexagonal (CAM-50)

| Paquete (`ec.edu.uce.camello.*`) | Qué contiene |
| --- | --- |
| `dominio.emparejamiento`, `dominio.postulaciones`, `dominio.ofertas`, `dominio.cuentas`, `dominio.catalogos`, `dominio.errores` | Modelos, reglas de negocio y errores del dominio sin dependencias externas. |
| `aplicacion.emparejamiento`, `aplicacion.emparejamiento.puerto.entrada`, `aplicacion.emparejamiento.puerto.salida` | Caso de uso `EmparejamientoServicio` y sus puertos de entrada y salida. |
| `aplicacion.postulaciones`, `aplicacion.postulaciones.puerto.entrada`, `aplicacion.postulaciones.puerto.salida` | Casos de uso `PostulacionServicio`, `TrabajoServicio`, `CalificacionServicio` y sus puertos. |
| `adaptador.entrada.web` | `RecomendacionControlador`, `PostulacionControlador`, `TrabajoControlador`, DTOs, mixins y `ManejadorDeErrores`. |
| `adaptador.entrada.heredado` | `HistorialDelNegocioAdaptador` y `NotasDeEstudiantesAdaptador` para que `cuentas` consulte notas vía `ConsultarNotas`. |
| `adaptador.salida.persistencia` | Adaptadores de salida de lo convertido: repositorios JDBC de postulaciones, trabajos, calificaciones, notas y `horario_aceptado`; `BandejaDeSalidaJdbc`; adaptadores MongoDB de emparejamiento (`DocumentosDeEstudianteMongo`, `GuardadosRepositorioMongo`, `OcupacionRepositorioMongo`, `ExperienciaRepositorioMongo`) y `DocumentosDeTurno`; `TransaccionSpring`. |
| `adaptador.salida.heredado` | Adaptadores puente temporales hacia `catalogos`, `cuentas` y `ofertas`. |
| `configuracion` | `ConfiguracionDeBasesRelacionales` (dos PostgreSQL y Flyway), `ConfiguracionDeMongo` (dos conexiones y estructura), `ConfiguracionDeEmparejamiento` y `ConfiguracionDePostulaciones` con los `@Bean` de aplicación. |

### Heredados del monolito (pendientes para CAM-51)

| Paquete (`ec.edu.uce.camello.*`) | Qué contiene |
| --- | --- |
| `catalogos` | Catálogos fijos (`CatalogoControlador`, `CatalogoServicio`, `CatalogoRepositorio`) sobre la base PostgreSQL `cuentas`. |
| `cuentas` (incluye `correo`, `dominio`, `seguridad`) | Registro, códigos, sesiones, perfiles, fotos y seguridad web (`ConfiguracionDeCuentas`, `ConfiguracionWeb`). Los repositorios de cuentas y perfiles usan PostgreSQL (`cuentas`); las sesiones y los códigos de ingreso usan Redis. |
| `ofertas` | Publicación, consulta y fotos de ofertas (`OfertaControlador`, `OfertaServicio`, `OfertaRepositorio`, `ReglasDeOferta`). `OfertaRepositorio` usa MongoDB (`ofertas`) y la lista de ofertas publicadas se cachea en Redis. |
| `sistema` | `SaludControlador` y `Salud` (`/v1/salud`, responde `"hexagonal"`). |

## Guía para Alex (CAM-51)

- **Paquetes heredados a migrar:** `catalogos`, `cuentas` (`cuentas.correo`, `cuentas.dominio`, `cuentas.seguridad`) y `ofertas`.
- **Adaptadores de `adaptador.salida.heredado` que se reemplazan:**
  - `ConsultaDeCatalogosHeredada` (puerto `ConsultaDeCatalogos`)
  - `ConsultaDeCuentasHeredada` (puerto `ConsultaDeCuentas`)
  - `ConsultaDeOfertasHeredada` (puerto `ConsultaDeOfertas`)
  - `ConsultaDeParticipantesHeredada` (puerto `ConsultaDeParticipantes`)
  - `GestionDeOfertasHeredada` (puerto `GestionDeOfertas`)
- **Adaptadores de `adaptador.entrada.heredado`:** `HistorialDelNegocioAdaptador` y `NotasDeEstudiantesAdaptador` sirven de puente mientras `cuentas` siga en formato monolítico; al migrar `cuentas`, sus casos de uso llaman directo al puerto `ConsultarNotas`.
- **Dónde se conectan los `@Bean`:** en `ec.edu.uce.camello.configuracion` (ahí ya viven `ConfiguracionDeEmparejamiento` y `ConfiguracionDePostulaciones`). Ahí se añaden las clases `@Configuration` para `catalogos`, `cuentas` y `ofertas`; hoy `ConfiguracionDeCuentas` y `ConfiguracionWeb` siguen en `cuentas.seguridad` (por ejemplo, `relojDelSistema` ya alimenta a `ConfiguracionDePostulaciones`).

## Bases de datos por módulo

La hexagonal usa tres motores y cada módulo tiene su propia base y su propio usuario. Ningún usuario puede entrar a la base de otro módulo. Todos los puertos están en `127.0.0.1`.

| Módulo | Motor | Base principal | Base de pruebas | Usuario | Puerto local |
| --- | --- | --- | --- | --- | --- |
| cuentas y catálogos | PostgreSQL 17 | `cuentas` | `cuentas_pruebas` | `cuentas` | 5438 |
| postulaciones | PostgreSQL 17 (mismo contenedor) | `postulaciones` | `postulaciones_pruebas` | `postulaciones` | 5438 |
| ofertas | MongoDB 8 | `ofertas` | `ofertas_pruebas` | `ofertas` | 27018 |
| emparejamiento | MongoDB 8 (mismo contenedor) | `emparejamiento` | `emparejamiento_pruebas` | `emparejamiento` | 27018 |
| sesiones y códigos, caché de ofertas | Redis 8 | 0 | 1 | con clave (`REDIS_CLAVE`) | 6380 |

- En PostgreSQL cada usuario es dueño de su base principal y de su base de pruebas; `PUBLIC` no tiene permiso de conexión. `cuentas` y `postulaciones` usan el mismo contenedor, pero bases y credenciales distintas.
- En MongoDB cada usuario se crea dentro de su base principal, tiene `readWrite` y `dbAdmin` sobre su base principal y la de pruebas, y se autentica con `authSource` igual al nombre de su base principal (`ofertas` o `emparejamiento`).
- Las claves de ejemplo están en [.env.example](.env.example). Son valores ficticios: en producción se cambian y nunca se escriben claves reales en el repositorio.

### Una sola fuente para la estructura

- **PostgreSQL:** los archivos `src/main/resources/db/cuentas/V*.sql` y `src/main/resources/db/postulaciones/V*.sql`. Los aplica Flyway desde la aplicación y también contenedores `flyway/flyway` del compose, con la misma tabla de historial `flyway_schema_history` y esquema `public`.
- **MongoDB:** `src/main/resources/db/mongo/ofertas.json` y `emparejamiento.json`. Cada uno es un arreglo ordenado de comandos de base (`create` con `validator` `$jsonSchema`, `createIndexes`). Los aplica la aplicación al arrancar y `mongosh` desde el compose. Si `create` responde código 48 (ya existe), se aplica `collMod` con el mismo validador; ejecutarlos dos veces no falla.
- **Redis:** no tiene esquema; sus claves se documentan más abajo.

### Datos de ejemplo

Los datos de ejemplo propios de la hexagonal están en `bases/datos/` y son los mismos datos y los mismos ids de [`datos/datos-ejemplo.sql`](../../datos/datos-ejemplo.sql), repartidos por módulo:

| Archivo | Base | Contenido |
| --- | --- | --- |
| `bases/datos/cuentas.sql` | `cuentas` | 4 estudiantes, 4 empleadores, perfiles, clases, habilidades, elecciones, negocios y rasgos. Los catálogos fijos vienen en las migraciones. |
| `bases/datos/postulaciones.sql` | `postulaciones` | 8 postulaciones, 3 trabajos, 2 calificaciones y `horario_aceptado` de los trabajos activos. |
| `bases/datos/ofertas.js` | `ofertas` | 20 ofertas y el `contador` de oferta en 20 (el siguiente id es 21). |
| `bases/datos/emparejamiento.js` | `emparejamiento` | 4 documentos de estudiante con guardadas, bloques, experiencia y `trabajosContados` (el trabajo terminado 1). |

Las bases `*_pruebas` quedan sin datos de ejemplo: solo tienen la estructura y los catálogos fijos que cargan las migraciones. Redis empieza vacío a propósito: las sesiones y códigos son temporales.

## Cómo levantar todo con Docker Compose

Necesitas Docker Desktop encendido. Desde esta carpeta, con un solo comando se levantan las bases, el backend y la web (en un clon nuevo también construye las imágenes):

```powershell
docker compose up -d
```

- Funciona desde un clon nuevo **sin crear `.env`**: `compose.yaml` trae valores locales por defecto, iguales a los de `.env.example`. Si prefieres cambiar claves, el secreto o los puertos, copia `.env.example` a `.env` y edítalo antes de levantar (en macOS/Linux usa `cp .env.example .env`); en particular cambia `CUENTAS_SECRETO` (mínimo 32 bytes) y las claves si vas a exponer el entorno.
- `docker compose up -d` levanta PostgreSQL, MongoDB y Redis, ejecuta los contenedores de un solo uso respetando `depends_on` y `service_completed_successfully`, y solo entonces arranca el backend (espera a `bases-listas`) y la web (espera al backend sano). Termina cuando todo está listo y devuelve un código distinto de cero si algún contenedor falla. Los tres motores quedan encendidos.
- No uses `--wait`: los contenedores de un solo uso terminan en 0 y `--wait` los trata como fallidos (con Docker Compose v5.8.0 devuelve salida 1 aunque todo esté bien). `up -d` ya espera toda la cadena con `depends_on`.
- Repetir el mismo comando no duplica ni pisa datos: las bases y usuarios se crean si faltan, Flyway valida el historial y los comandos de estructura se pueden aplicar dos veces. Los datos de ejemplo se cargan solo si su base está vacía (`cuenta`, `postulacion`, `oferta` o `estudiante`), de forma atómica en PostgreSQL; si la base ya tiene datos, no se vuelven a insertar.
- El compose se llama `camello-hexagonal`.

Servicios levantados:

- **Web (React + Nginx):** <http://localhost:5173>, compilada con `VITE_API_URL=http://localhost:8083/v1` desde `compose.yaml`, así que ya usa la hexagonal.
- **Backend (Spring Boot):** <http://localhost:8083/v1/salud>
- **PostgreSQL 17:** `localhost:5438` (bases `cuentas` y `postulaciones`)
- **MongoDB 8:** `localhost:27018` (bases `ofertas` y `emparejamiento`)
- **Redis 8:** `localhost:6380` (sesiones, códigos y caché de ofertas)
- **Correo de prueba:** ver códigos con `docker compose logs -f correo`

La web elige el backend con `VITE_API_URL`. En `web/src/api/arquitecturas.ts`, `hexagonal` corresponde a `http://localhost:8083/v1`. Si la ejecutas fuera de Docker, copia `web/.env.example` a `web/.env`, pon esa dirección y corre `npm run dev` en `web/` (ver [web/README.md](../../web/README.md)).

Para levantar **solo las bases** (sin construir ni arrancar backend ni web), por ejemplo para correr las pruebas desde tu máquina:

```powershell
docker compose up -d bases-listas
```

Para detener todo:

```powershell
docker compose down
```

### Detener y borrar solo este proyecto

Para borrar las bases, los volúmenes y la red **solo de este proyecto** y recrear desde cero:

```powershell
docker compose down -v --remove-orphans
docker compose up -d
```

`docker compose down -v` solo elimina los contenedores, la red y los volúmenes del proyecto compose `camello-hexagonal` (`datos-postgres`, `datos-mongo`, `datos-redis`, `datos-fotos` y `datos-correo` de ese proyecto). No toca contenedores ni volúmenes de otros proyectos. Ojo: `-v` borra los datos guardados.

## Cómo ejecutar y probar la aplicación

### Desarrollo local (sin contenedores para backend y web)

1. Levantar solo las bases desde `arquitecturas/03-hexagonal`: `docker compose up -d bases-listas` (o el comando completo de arriba si además quieres backend y web en Docker).
2. Copiar `.env.example` a `.env` en `arquitecturas/03-hexagonal` si aún no existe. El `.env` tiene las variables `POSTGRES_PUERTO`, `MONGO_PUERTO`, `REDIS_PUERTO`, `POSTGRES_CLAVE_ADMIN`, `MONGO_CLAVE_ADMIN`, `CUENTAS_BD_CLAVE`, `POSTULACIONES_BD_CLAVE`, `OFERTAS_BD_CLAVE`, `EMPAREJAMIENTO_BD_CLAVE`, `REDIS_CLAVE`, `CUENTAS_SECRETO`, `CUENTAS_DIRECTORIO_FOTOS`, `CORREO_LOCAL_ARCHIVO` y `ORIGENES_WEB`. `CUENTAS_SECRETO` es obligatorio (mínimo 32 bytes): la aplicación no arranca sin él (el contenedor del compose sí trae un valor por defecto).
3. Ejecutar las pruebas unitarias, de integración y de arquitectura desde `arquitecturas/03-hexagonal`: `./mvnw -B test` (en Windows PowerShell: `.\mvnw.cmd -B test`). Las pruebas usan las bases `cuentas_pruebas`, `postulaciones_pruebas`, `ofertas_pruebas`, `emparejamiento_pruebas` y Redis en la base 1, configuradas en `src/test/resources/application-test.yaml`. Nunca usan las bases principales. Como MongoDB y Redis no participan en `@Transactional`, cada prueba limpia sus propios datos. La prueba `DireccionDeDependenciasTest` (ArchUnit) falla si el dominio o la aplicación dependen de adaptadores, Spring, JDBC u otra infraestructura.
4. Arrancar la aplicación en `http://localhost:8083/v1`: `./mvnw spring-boot:run` (en Windows PowerShell: `.\mvnw.cmd spring-boot:run`).
5. Con la aplicación corriendo, ejecutar las pruebas de aceptación desde la raíz del repo:

```powershell
$env:API_URL = 'http://localhost:8083/v1'
$env:CORREO_LOCAL_ARCHIVO = 'arquitecturas/03-hexagonal/correo-local/bandeja.log'
node --test compartido/pruebas-aceptacion/aceptacion.test.mjs
```

### Pruebas de aceptación contra los contenedores

Con el entorno de Docker Compose arriba, ejecutar desde la raíz del repo:

```powershell
$env:API_URL = 'http://localhost:8083/v1'
$env:CORREO_DOCKER_CONTENEDOR = 'camello-hexagonal-correo-1'
node --test compartido/pruebas-aceptacion/aceptacion.test.mjs
```

Antes de CAM-62 esta arquitectura usaba la PostgreSQL del monolito en el puerto `5434` con el esquema `hexagonal`. Eso ya no aplica: ahora tiene sus propias bases en los puertos `5438`, `27018` y `6380`.

## Claves de Redis

Redis no tiene esquema. Estas son sus claves y su vencimiento:

| Clave | Tipo | Contenido | Vencimiento |
| --- | --- | --- | --- |
| `sesion:{id}` | hash | Datos de la sesión: cuenta, huella del token de renovación, fechas y cierre. | Vence con el token de renovación. |
| `sesion:contador` | entero | Genera los ids de sesión. | No vence. |
| `codigo:{cuentaId}` | hash | Huella del código, fechas, intentos fallidos y uso. | 10 minutos; un código nuevo anula el anterior. |
| `ofertas:publicadas` | texto JSON | Caché de ofertas publicadas. | 30 segundos; se borra al publicar, cerrar, reabrir o cambiar la foto. |

- El código de ingreso es de un solo uso y tiene un máximo de intentos. La renovación usa el token una sola vez; si se reutiliza un token ya usado, la sesión se cierra.
- Las decisiones de leer y luego escribir son atómicas (script Lua o comparar y cambiar): dos peticiones simultáneas no pueden usar el mismo código ni renovar dos veces con el mismo token. Una sesión cerrada sigue rechazando el token de acceso.
- Si Redis no está disponible se responde error; nunca se deja pasar una sesión sin comprobar.
- Si la caché de ofertas falla, las ofertas publicadas se leen de MongoDB.
- Redis usa clave (`requirepass`), `appendonly yes` y `maxmemory-policy noeviction`: no expulsa claves por memoria.
- La aplicación usa la base 0; las pruebas usan la base 1.

## Bandeja de salida

En la base `postulaciones` están las tablas `horario_aceptado` y `evento_saliente`. Se inspiran en el diseño de `04-microservicios/postulaciones`, pero aquí no hay RabbitMQ: la entrega es local entre los adaptadores de la hexagonal.

- Al **aceptar** una postulación, en una sola transacción local de `postulaciones`: se toma un candado por oferta y otro por estudiante con `pg_advisory_xact_lock` (espacios de claves distintos y siempre en el mismo orden), se revisa el estado, que la oferta no tenga ya una aceptada, que el turno no choque contra `horario_aceptado`, se guarda la decisión, se crea el trabajo, se guarda el horario en `horario_aceptado` y se guarda el evento `POSTULACION_ACEPTADA` en `evento_saliente`.
- **Deshacer** (`ELECCION_DESHECHA`) y **terminar** un trabajo (`TRABAJO_TERMINADO`) guardan su evento en la misma transacción. Deshacer debe liberar el horario en Emparejamiento; antes lo hacía un borrado en cascada entre módulos que ya no existe.
- Al confirmar la transacción se intenta entregar el evento de inmediato. Si falla, la petición **no** falla: el evento queda pendiente y un `@Scheduled` lo reintenta (`intentos`, `proximo_intento`, `ultimo_error`, `publicado_en`).
- La entrega respeta el orden de creación (`id` de `evento_saliente`): un evento `POSTULACION_ACEPTADA` atrasado nunca puede aplicarse después de su `ELECCION_DESHECHA`. Un candado impide que dos copias del backend publiquen a la vez, y un evento de una oferta que falla no frena los eventos de las demás ofertas.
- `postular` responde `OFERTA_CERRADA` si en `postulaciones` ya hay una aceptada para esa oferta, aunque Ofertas todavía no se haya enterado por el evento.
- Los puertos y adaptadores aíslan la infraestructura: el caso de uso habla con puertos y el dominio no conoce `evento_saliente` ni eventos de infraestructura.

## A favor y en contra

| A favor | En contra |
| --- | --- |
| El dominio se prueba sin base de datos; cambiar una tecnología no toca el negocio. | Más clases e interfaces que en un monolito simple. |
| Cada módulo usa el motor que le sirve (SQL, documentos o Redis) sin compartir bases. | Tres motores que operar, sin transacción común entre módulos y con consistencia eventual (ver [ADR 0005](../../docs/adr/0005-persistencia-poliglota.md)). |

## Diagrama de bajo nivel

Está en [diagrama-bajo-nivel.md](diagrama-bajo-nivel.md).

## Definición de sincronizada

Esta arquitectura está sincronizada cuando pasa el 100 % de las [pruebas de aceptación](../../compartido/pruebas-aceptacion/).