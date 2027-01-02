# Servicio de Postulaciones (CAM-54)

- **Puerto local:** 8088
- **Base propia:** `postulaciones` (PostgreSQL, migraciones Flyway V1–V2)
- **Prefijo HTTP:** `/v1`

Gestiona postulaciones, trabajos y calificaciones. Pide por HTTP a Cuentas, Ofertas y Emparejamiento lo que necesita en el momento y avisa por eventos (RabbitMQ) lo que ya pasó. Nunca lee la base de otro servicio.

## Endpoints públicos

Los mismos del contrato OpenAPI en `/v1`:

- `POST /v1/postulaciones`, `GET /v1/postulaciones/enviadas`, `GET /v1/postulaciones/recibidas`, `PUT /v1/postulaciones/{id}/estado`
- `GET /v1/trabajos`, `PUT /v1/trabajos/{id}/estado`
- `GET /v1/trabajos/{id}/calificaciones`, `POST /v1/trabajos/{id}/calificaciones`, `GET /v1/calificaciones?cuentaId=`
- `GET /v1/salud`

## Endpoints internos

- `GET /v1/interno/notas/estudiantes/{id}` → `{promedio, cantidad}`
- `GET /v1/interno/notas/negocios/{id}` → `{promedio, cantidad}`
- `GET /v1/interno/negocios/{id}/estudiantes-que-trabajaron` → `{cantidad}`

## Eventos que publica (RabbitMQ)

Guardados en `evento_saliente` dentro de la misma transacción local que el cambio de estado y publicados después por `PublicadorDeOutbox` (confirmación del broker y reintentos si RabbitMQ está caído). Intercambio `camello.eventos`.

| Routing key | Cuándo | `datos` |
| --- | --- | --- |
| `postulacion.aceptada` | Al aceptar una postulación. | `postulacionId`, `ofertaId`, `estudianteId`, `trabajoId`, `tituloOferta`, `turno`, `categoria` |
| `eleccion.deshecha` | Al deshacer una aceptación antes de empezar el trabajo. | `postulacionId`, `ofertaId`, `estudianteId`, `trabajoId` |
| `trabajo.terminado` | Al terminar un trabajo. | `trabajoId`, `ofertaId`, `estudianteId`, `categoria` |
| `calificaciones.visibles` | Cuando las dos partes ya calificaron el periodo. | `trabajoId`, `ofertaId`, `estudianteId`, `negocioId`, `periodo` |

## Aceptar sin una transacción única

Primero valida Ofertas y Emparejamiento por HTTP. Si alguno no responde, devuelve `503 SERVICIO_NO_DISPONIBLE` sin escribir nada. Después guarda el cambio y el evento en su transacción local. El paso a paso y el diagrama están en el [README de microservicios](../README.md).

## Configuración y pruebas

Copiar `.env.example` como `.env`. Si RabbitMQ no está arriba, el servicio arranca igual y la bandeja de salida reintenta.

```powershell
.\mvnw.cmd test
```

Las pruebas usan H2 en modo PostgreSQL, apagan RabbitMQ, simulan Cuentas, Ofertas y Emparejamiento por HTTP y sustituyen la mensajería por una de prueba.
