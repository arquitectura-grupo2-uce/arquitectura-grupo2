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

- **CAM-50:** base en el puerto `8083` con el esquema `hexagonal` en PostgreSQL (migraciones `V1`–`V7`). Se convirtieron a hexagonal `emparejamiento` y `postulaciones` con sus modelos en `dominio`, casos de uso y puertos en `aplicacion`, controladores en `adaptador.entrada.web`, repositorios JDBC en `adaptador.salida.persistencia`, adaptadores puente en `adaptador.entrada.heredado` y `adaptador.salida.heredado`, y cableado `@Bean` en `configuracion`.
- **CAM-52:** adaptadores en memoria en `src/test` (`adaptador.salida.memoria`) y pruebas de los casos de uso que corren sin Docker. La web ya deja elegir la arquitectura en la entrada.
- **Pendiente (CAM-51):** migrar `catalogos`, `cuentas` y `ofertas` al enfoque hexagonal y reemplazar los adaptadores heredados.
- **CAM-53:** la base, el backend y la web se levantan juntos con Docker Compose; la prueba de arquitectura `DireccionDeDependenciasTest` (ArchUnit) se ejecuta en el CI junto con las [pruebas de aceptación](../../compartido/pruebas-aceptacion/) contra el puerto `8083`.

## Paquetes

### Convertidos a hexagonal (CAM-50)

| Paquete (`ec.edu.uce.camello.*`) | Qué contiene |
| --- | --- |
| `dominio.emparejamiento`, `dominio.postulaciones`, `dominio.ofertas`, `dominio.cuentas`, `dominio.catalogos`, `dominio.errores` | Modelos, reglas de negocio y errores del dominio sin dependencias externas. |
| `aplicacion.emparejamiento`, `aplicacion.emparejamiento.puerto.entrada`, `aplicacion.emparejamiento.puerto.salida` | Caso de uso `EmparejamientoServicio` y sus puertos de entrada y salida. |
| `aplicacion.postulaciones`, `aplicacion.postulaciones.puerto.entrada`, `aplicacion.postulaciones.puerto.salida` | Casos de uso `PostulacionServicio`, `TrabajoServicio`, `CalificacionServicio` y sus puertos. |
| `adaptador.entrada.web` | `RecomendacionControlador`, `PostulacionControlador`, `TrabajoControlador`, DTOs, mixins y `ManejadorDeErrores`. |
| `adaptador.entrada.heredado` | `HistorialDelNegocioAdaptador` y `NotasDeEstudiantesAdaptador` para que `cuentas` consulte notas vía `ConsultarNotas`. |
| `adaptador.salida.persistencia` | Repositorios JDBC (`*RepositorioJdbc`) y `TransaccionSpring`. |
| `adaptador.salida.heredado` | Adaptadores puente temporales hacia `catalogos`, `cuentas` y `ofertas`. |
| `configuracion` | `ConfiguracionDeEmparejamiento` y `ConfiguracionDePostulaciones` con los `@Bean` de aplicación. |

### Heredados del monolito (pendientes para CAM-51)

| Paquete (`ec.edu.uce.camello.*`) | Qué contiene |
| --- | --- |
| `catalogos` | Catálogos fijos (`CatalogoControlador`, `CatalogoServicio`, `CatalogoRepositorio`). |
| `cuentas` (incluye `correo`, `dominio`, `seguridad`) | Registro, códigos, sesiones, perfiles, fotos y seguridad web (`ConfiguracionDeCuentas`, `ConfiguracionWeb`). |
| `ofertas` | Publicación, consulta y fotos de ofertas (`OfertaControlador`, `OfertaServicio`, `OfertaRepositorio`, `ReglasDeOferta`). |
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
- **Dónde se conectan los `@Bean`:** en `ec.edu.uce.camello.configuracion` (donde ya viven `ConfiguracionDeEmparejamiento` y `ConfiguracionDePostulaciones`). Ahí se añaden las clases `@Configuration` para `catalogos`, `cuentas` y `ofertas`; hoy `ConfiguracionDeCuentas` y `ConfiguracionWeb` siguen en `cuentas.seguridad` (por ejemplo, `relojDelSistema` ya alimenta a `ConfiguracionDePostulaciones`).

## Cómo ejecutar y probar

### Con Docker Compose (recomendado)

Necesitas Docker Desktop encendido. Desde esta carpeta, con un solo comando se construyen y levantan la base, el backend y la web:

```powershell
docker compose up -d --build --wait
```

Funciona desde un clon nuevo sin crear `.env`, porque `compose.yaml` trae valores locales por defecto (`BD_PUERTO=5435` para no chocar con `01-monolitica` ni `02-monolito-modular`). Si prefieres cambiar la clave, el secreto o el puerto, copia `.env.example` a `.env` y edítalo antes de levantar (en macOS/Linux usa `cp .env.example .env`); en particular cambia `BD_CLAVE` y `CUENTAS_SECRETO` (mínimo 32 caracteres) si vas a exponer el entorno.

Servicios levantados:
- **Web (React + Nginx):** <http://localhost:5173>, compilada con `VITE_API_URL=http://localhost:8083/v1` desde `compose.yaml`, así que ya usa la hexagonal.
- **Backend (Spring Boot):** <http://localhost:8083/v1/salud>
- **Base de datos (PostgreSQL 17):** `localhost:5435`
- **Correo de prueba:** ver códigos con `docker compose logs -f correo`

La web elige el backend con `VITE_API_URL`. En `web/src/api/arquitecturas.ts`, `hexagonal` corresponde a `http://localhost:8083/v1`. Si la ejecutas fuera de Docker, copia `web/.env.example` a `web/.env`, pon esa dirección y corre `npm run dev` en `web/` (ver [web/README.md](../../web/README.md)).

Para detener todo:

```powershell
docker compose down
```

### Desarrollo local (sin contenedores para backend y web)

La base de datos queda aislada en el esquema `hexagonal` (`currentSchema=hexagonal` en `application.yaml`).

1. Levantar solo la base de datos desde `arquitecturas/03-hexagonal`:

```powershell
docker compose up -d --wait base-datos
```

2. Copiar `.env.example` a `.env` en `arquitecturas/03-hexagonal` (`BD_PUERTO=5435` por defecto) y definir `CUENTAS_SECRETO` (mínimo 32 bytes).
3. Ejecutar las pruebas unitarias, de integración y de arquitectura desde `arquitecturas/03-hexagonal`: `./mvnw -B test` (en Windows PowerShell: `.\mvnw.cmd -B test`). Flyway crea el esquema `hexagonal` y aplica `V1`–`V7`. La prueba `DireccionDeDependenciasTest` (ArchUnit) falla si el dominio o la aplicación dependen de adaptadores, Spring, JDBC u otra infraestructura.
4. Arrancar la aplicación en `http://localhost:8083/v1`: `./mvnw spring-boot:run` (en Windows PowerShell: `.\mvnw.cmd spring-boot:run`).
5. Con la aplicación corriendo, ejecutar las pruebas de aceptación desde la raíz del repo:

```powershell
$env:API_URL = 'http://localhost:8083/v1'
$env:CORREO_LOCAL_ARCHIVO = 'arquitecturas/03-hexagonal/correo-local/bandeja.log'
node --test compartido/pruebas-aceptacion/aceptacion.test.mjs
```

### Datos de ejemplo

Con el entorno de Docker Compose arriba y las migraciones aplicadas, los datos de ejemplo se cargan en el esquema `hexagonal`. Los comandos están en [datos/README.md](../../datos/README.md#cómo-cargarlos).

### Pruebas de aceptación contra los contenedores

Con el entorno de Docker Compose arriba, ejecutar desde la raíz del repo:

```powershell
$env:API_URL = 'http://localhost:8083/v1'
$env:CORREO_DOCKER_CONTENEDOR = 'camello-hexagonal-correo-1'
node --test compartido/pruebas-aceptacion/aceptacion.test.mjs
```

## Probar los casos de uso sin base de datos

Cada puerto de salida tiene dos adaptadores: el de siempre, que usa PostgreSQL o los módulos heredados, y uno en memoria, que guarda todo en listas y mapas. `CamelloEnMemoria` arma los mismos casos de uso con los adaptadores en memoria, igual que hace `configuracion` con los reales. Para eso no se cambió nada en `dominio` ni en `aplicacion`.

```powershell
.\mvnw.cmd -B test "-Dtest=*EnMemoriaTest"
```

Estas pruebas corren con Docker apagado. Recorren postular, aceptar, deshacer, terminar y calificar por los puertos de entrada.

- `ContratoDePostulacionRepositorio` tiene las pruebas que debe pasar cualquier adaptador de ese puerto. Las heredan el de memoria y el de PostgreSQL, así sabemos que los dos se portan igual.
- `TransaccionEnMemoria` no deshace los cambios si algo falla. Eso, los bloqueos y las consultas SQL se siguen probando con PostgreSQL.

## Elegirla desde la web

En la entrada de la web, la lista **Arquitectura** cambia el backend que responde. Elige «Hexagonal» con el backend encendido en el `8083`. Cada arquitectura guarda su propia sesión, así que hay que entrar la primera vez en cada una.

## A favor y en contra

| A favor | En contra |
| --- | --- |
| El dominio se prueba sin base de datos; cambiar una tecnología no toca el negocio. | Más clases e interfaces que en un monolito simple. |

## Diagrama de bajo nivel

Está en [diagrama-bajo-nivel.md](diagrama-bajo-nivel.md).

## Definición de sincronizada

Esta arquitectura está sincronizada cuando pasa el 100 % de las [pruebas de aceptación](../../compartido/pruebas-aceptacion/).
