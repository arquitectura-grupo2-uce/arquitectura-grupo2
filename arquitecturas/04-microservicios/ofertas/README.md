# Servicio de Ofertas (CAM-55)

- **Puerto local:** 8086
- **Base propia:** `ofertas` (PostgreSQL, migraciones Flyway V1–V2: `categoria`, `oferta`, `oferta_habilidad`, `oferta_tarea`, `evento_saliente`, `evento_procesado`)
- **Prefijo HTTP:** `/v1`

Gestiona las ofertas de trabajo de los negocios y sus fotos. Pide por HTTP a Cuentas el rol de la cuenta, el nombre y el barrio del negocio (`/v1/interno/cuentas/{id}/rol`, `/v1/interno/negocios/{id}/local`, `/v1/interno/negocios/locales`); si Cuentas no responde, devuelve `503 SERVICIO_NO_DISPONIBLE`. Nunca lee la base de otro servicio.

## Endpoints públicos

Los mismos del contrato OpenAPI en `/v1`:

- `POST /v1/ofertas`, `GET /v1/ofertas/mias`, `GET /v1/ofertas/{ofertaId}`, `PUT /v1/ofertas/{ofertaId}/foto`
- `GET /v1/fotos/ofertas/**` (archivos locales de fotos de ofertas)
- `GET /v1/salud`

## Endpoints internos

- `GET /v1/interno/ofertas/{id}` → `Oferta` completa; `404 NO_EXISTE` si no existe
- `GET /v1/interno/ofertas/publicadas` → lista de `Oferta` en estado `PUBLICADA`
- `GET /v1/interno/ofertas?ids=1,2,3` → lista de las `Oferta` que existan de esos ids
- `GET /v1/interno/negocios/{id}/ofertas/ids` → lista de ids de todas las ofertas del negocio (`PUBLICADA` o `CERRADA`)

## Eventos (RabbitMQ)

Intercambio `camello.eventos` (`topic`, durable).

- **Publica** (en `evento_saliente` dentro de la misma transacción local que `POST /v1/ofertas`, enviado por `PublicadorDeOutbox`):
  - `OfertaPublicada` (`oferta.publicada`): `{ofertaId, negocioId, categoria}`
- **Consume** (cola durable `ofertas.eventos`, idempotente por `id` del sobre en `evento_procesado` dentro de la misma transacción; mensajes inválidos se descartan sin bloquear la cola):
  - `PostulacionAceptada` (`postulacion.aceptada`): cambia el estado de la oferta a `CERRADA`
  - `EleccionDeshecha` (`eleccion.deshecha`): reabre la oferta a `PUBLICADA`

## Configuración y pruebas

Copiar `.env.example` como `.env`. `CUENTAS_SECRETO` es obligatorio (mínimo 32 bytes). Si RabbitMQ está caído, el servicio arranca y responde igual, la bandeja de salida reintenta y el consumidor reintenta en segundo plano.

```powershell
.\mvnw.cmd test
```

Las pruebas usan H2 en modo PostgreSQL, apagan RabbitMQ (`EVENTOS_HABILITADOS=false`), simulan Cuentas por HTTP y sustituyen la mensajería por una de prueba.
