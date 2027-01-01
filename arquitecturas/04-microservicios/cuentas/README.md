# Servicio de Cuentas (CAM-55)

- **Puerto local:** 8085
- **Base propia:** `cuentas` (PostgreSQL, migraciones Flyway V1–V5 propias: solo catálogos y tablas de cuentas)
- **Prefijo HTTP:** `/v1`

Gestiona cuentas, perfiles de estudiante y negocio, horarios de clases, códigos de ingreso y sesiones. Pide por HTTP a Postulaciones la nota visible y el historial de negocios (sin eventos todavía); si Postulaciones no responde, muestra la última nota y cantidad conocidas y no falla.

## Endpoints públicos

Los mismos del contrato OpenAPI en `/v1`:

- `GET /salud`
- `GET /catalogos`
- `POST /cuentas`, `POST /codigos`, `POST /sesiones`, `POST /sesiones/renovacion`, `DELETE /sesiones/actual`
- `GET` y `PUT /estudiantes/yo`, `GET` y `PUT /negocios/yo`, `GET /negocios/{negocioId}`
- `GET /fotos/**`

## Endpoints internos

- `GET /v1/interno/estudiantes/{id}/perfil` → `{carrera, sector, habilidades[], clases[], vecesPorGusto{}}`; `409 PERFIL_INCOMPLETO` si no completó el perfil
- `GET /v1/interno/estudiantes/{id}/postulante` → `{id, nombre, carrera, semestre, fotoUrl, habilidades[]}` (nunca incluye el sector privado)
- `GET /v1/interno/negocios/{id}/direccion` → `{direccion}`
- `GET /v1/interno/cuentas/{id}/rol` → `{rol}`
- `GET /v1/interno/negocios/{id}/local` → `{nombre, barrio}`; `404 NO_EXISTE` si no completó el perfil
- `GET /v1/interno/negocios/locales` → lista de `{negocioId, nombre, barrio}`

## Configuración y pruebas

Copiar `.env.example` como `.env`. `CUENTAS_SECRETO` es obligatorio (mínimo 32 bytes).

Las pruebas usan H2 en modo PostgreSQL, simulan Postulaciones por HTTP y no necesitan Docker ni PostgreSQL.

```powershell
.\mvnw.cmd test
```
