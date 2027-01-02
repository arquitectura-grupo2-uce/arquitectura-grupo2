# Servicio de Cuentas (CAM-55)

- **Puerto local:** 8085
- **Base propia:** `cuentas` (PostgreSQL, migraciones Flyway V1–V6: catálogos, cuentas, perfiles, sesiones, `nota_conocida` y `evento_saliente`)
- **Prefijo HTTP:** `/v1`

Gestiona cuentas, perfiles de estudiante y negocio, horarios de clases, códigos de ingreso y sesiones. Pide por HTTP a Postulaciones la nota visible y el historial de negocios; si Postulaciones no responde, muestra la última nota y cantidad conocidas y no falla.

## Endpoints públicos

Los mismos del contrato OpenAPI en `/v1`:

- `GET /v1/salud`
- `GET /v1/catalogos`
- `POST /v1/cuentas`, `POST /v1/codigos`, `POST /v1/sesiones`, `POST /v1/sesiones/renovacion`, `DELETE /v1/sesiones/actual`
- `GET` y `PUT /v1/estudiantes/yo`, `GET` y `PUT /v1/negocios/yo`, `GET /v1/negocios/{negocioId}`
- `GET /v1/fotos/**`

## Endpoints internos

- `GET /v1/interno/estudiantes/{id}/perfil` → `{carrera, sector, habilidades[], clases[], vecesPorGusto{}}`; `409 PERFIL_INCOMPLETO` si no completó el perfil
- `GET /v1/interno/estudiantes/{id}/postulante` → `{id, nombre, carrera, semestre, fotoUrl, habilidades[]}` (nunca incluye el sector privado)
- `GET /v1/interno/negocios/{id}/direccion` → `{direccion}`
- `GET /v1/interno/cuentas/{id}/rol` → `{rol}`
- `GET /v1/interno/negocios/{id}/local` → `{nombre, barrio}`; `404 NO_EXISTE` si no completó el perfil
- `GET /v1/interno/negocios/locales` → lista de `{negocioId, nombre, barrio}`

## Eventos que publica (RabbitMQ)

Guardados en `evento_saliente` dentro de la misma transacción local al guardar el perfil de estudiante o de negocio, y publicados después por `PublicadorDeOutbox` al intercambio `camello.eventos`:

- `PerfilActualizado` (`perfil.actualizado`): únicamente `{cuentaId, rol}` (nunca incluye sector, dirección ni correo).

## Configuración y pruebas

Copiar `.env.example` como `.env`. `CUENTAS_SECRETO` es obligatorio (mínimo 32 bytes). Si RabbitMQ está caído, el servicio arranca y responde igual y la bandeja de salida reintenta.

Las pruebas usan H2 en modo PostgreSQL, apagan RabbitMQ, simulan Postulaciones por HTTP y sustituyen la mensajería por una de prueba.

```powershell
.\mvnw.cmd test
```
