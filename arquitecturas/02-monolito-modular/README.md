# Monolito modular

- **Estado:** Confirmada
- **Responsable:** Alex
- **Puerto local:** 8082

## La idea

Un solo despliegue, pero dividido por dentro en módulos que siguen los contextos delimitados del dominio (Cuentas, Ofertas, Emparejamiento y Postulaciones). Cada módulo expone una interfaz pública y esconde el resto.

## Reglas que debe cumplir

- Un módulo por contexto del [mapa de contextos](../../docs/dominio/mapa-de-contextos.md).
- Un módulo solo usa la interfaz pública de otro, nunca sus clases internas.
- Las reglas entre módulos se verifican en el CI (Spring Modulith o ArchUnit).

## Estado de avance

- **CAM-46:** base en el puerto `8082` con esquema por defecto `modular` y módulos `emparejamiento` y `postulaciones` aislados mediante `V8__esquemas_emparejamiento_y_postulaciones.sql` (sin modificar `V1`–`V7`). Se exponen `EmparejamientoApi` (consumida por `postulaciones`) y `PostulacionesApi`.
- **CAM-47:** módulos `cuentas` y `ofertas` aislados mediante `V9__esquemas_cuentas_y_ofertas.sql`. Se exponen `CuentasApi` y `OfertasApi`, y sus repositorios y servicios dejan de ser públicos (menos `SesionServicio`, que lo usa el paquete `seguridad` del mismo módulo).
- **CAM-48:** la web, el backend y la base se levantan juntos con Docker Compose; la web apunta al `8082` y los datos de ejemplo se cargan en los esquemas de cada módulo.
- **CAM-49:** fronteras entre módulos verificadas con ArchUnit (`FronterasDeModulosTest`) y job `pruebas-aceptacion-modular` en el CI contra el puerto `8082`.

## Qué puede usar un módulo de otro

| Módulo | Interfaz pública | También se puede usar |
| --- | --- | --- |
| Cuentas | `CuentasApi` | Los datos que devuelve, `ArchivoDeFoto`, `Rol`, y de `seguridad`: `Publico`, `RequiereRol` y `SesionAutenticada`. |
| Ofertas | `OfertasApi` | `Oferta` y `Turno`. |
| Emparejamiento | `EmparejamientoApi` | `Recomendacion`, `Afinidad` y `Choque`. |
| Postulaciones | `PostulacionesApi` | Los datos que devuelve. |

Cuentas necesita las notas, pero no puede depender de Postulaciones porque se formaría un ciclo. Por eso declara `HistorialDelNegocio` y `NotasDeEstudiantes`, y Postulaciones los implementa.

`catalogos` son listas fijas que todos leen a través de `CatalogoServicio`, así que se quedan en el esquema `modular`.

## Esquemas de base de datos

| Esquema | Tablas |
| --- | --- |
| `modular` | Esquema por defecto de Flyway y las listas de `catalogos`. |
| `cuentas` | `cuenta`, `estudiante`, `estudiante_habilidad`, `clase`, `eleccion`, `negocio`, `negocio_rasgo`, `codigo_ingreso`, `sesion`. |
| `ofertas` | `oferta`, `oferta_habilidad`, `oferta_tarea`. |
| `emparejamiento` | `oferta_guardada`, `bloque_ocupado`, `experiencia`. |
| `postulaciones` | `postulacion`, `trabajo`, `calificacion`, `calificacion_etiqueta`. |

## Cómo ejecutarla

Necesitas Docker Desktop encendido. Desde esta carpeta, con un solo comando se construyen y levantan la base, el backend y la web:

```powershell
docker compose up -d --build --wait
```

Funciona desde un clon nuevo sin crear `.env`, porque `compose.yaml` trae valores locales por defecto (`BD_PUERTO=5436` para no chocar con `01-monolitica`). Si prefieres cambiar la clave, el secreto o el puerto, copia `.env.example` a `.env` y edítalo antes de levantar (en macOS/Linux usa `cp .env.example .env`); en particular cambia `BD_CLAVE` y `CUENTAS_SECRETO` (mínimo 32 caracteres) si vas a exponer el entorno.

Servicios levantados:
- **Web (React + Nginx):** <http://localhost:5173>, compilada con `VITE_API_URL=http://localhost:8082/v1` desde `compose.yaml`, así que ya usa el monolito modular.
- **Backend (Spring Boot):** <http://localhost:8082/v1/salud>
- **Base de datos (PostgreSQL 17):** `localhost:5436`
- **Correo de prueba:** ver códigos con `docker compose logs -f correo`

La web elige el backend con `VITE_API_URL`. En `web/src/api/arquitecturas.ts`, `monolito-modular` corresponde a `http://localhost:8082/v1`. Si la ejecutas fuera de Docker, copia `web/.env.example` a `web/.env`, pon esa dirección y corre `npm run dev` en `web/` (ver [web/README.md](../../web/README.md)).

Para detener todo:

```powershell
docker compose down
```

### Datos de ejemplo

Con el entorno arriba, los datos de ejemplo se cargan en los esquemas `modular`, `cuentas`, `ofertas`, `postulaciones` y `emparejamiento`. Los comandos, que sirven el mismo archivo que las demás arquitecturas, están en [datos/README.md](../../datos/README.md#cómo-cargarlos).

### Pruebas

1. Ejecutar las pruebas unitarias y de integración: `./mvnw -B test` (en Windows PowerShell: `.\mvnw.cmd -B test`). Necesitan PostgreSQL accesible con las variables `BD_*` y `CUENTAS_SECRETO` (en `.env` o en el entorno).
2. Con el entorno arriba, ejecutar las pruebas de aceptación desde la raíz del repo:

```powershell
$env:API_URL = 'http://localhost:8082/v1'
$env:CORREO_DOCKER_CONTENEDOR = 'camello-monolito-modular-correo-1'
node --test compartido/pruebas-aceptacion/aceptacion.test.mjs
```

Si el backend corre en tu máquina y no en Docker, apunta `CORREO_LOCAL_ARCHIVO` a tu bandeja local (`arquitecturas/02-monolito-modular/correo-local/bandeja.log`) en lugar de usar el contenedor de correo.

## A favor y en contra

| A favor | En contra |
| --- | --- |
| Orden de microservicios con la simpleza de un solo despliegue. | Exige disciplina: sin las pruebas de reglas, vuelve a ser un monolito acoplado. |

## Diagrama de bajo nivel

Está en [diagrama-bajo-nivel.md](diagrama-bajo-nivel.md).

## Definición de sincronizada

Esta arquitectura está sincronizada cuando pasa el 100 % de las [pruebas de aceptación](../../compartido/pruebas-aceptacion/).
