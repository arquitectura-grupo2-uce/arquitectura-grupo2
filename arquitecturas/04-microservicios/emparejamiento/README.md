# Servicio de Emparejamiento (CAM-54)

- **Puerto local:** 8087
- **Base propia:** `emparejamiento` (PostgreSQL, migraciones Flyway V1–V4)
- **Prefijo HTTP:** `/v1`

Calcula recomendaciones, guardados, choque de horario y afinidad usando datos que pide por HTTP a Cuentas y Ofertas. Nunca lee la base de otro servicio.

## Endpoints públicos

Los mismos del contrato OpenAPI en `/v1`:

- `GET /v1/recomendaciones` (sesión de estudiante)
- `GET /v1/recomendaciones/{ofertaId}`
- `PUT /v1/guardados/{ofertaId}` y `DELETE /v1/guardados/{ofertaId}`
- `GET /v1/salud`

## Endpoint interno

- `GET /v1/interno/emparejamiento/evaluaciones?estudianteId=&ofertaId=` → `{estudianteId, ofertaId, choca, choque, afinidad}`. Lo llama Postulaciones al postular y al aceptar.

## Eventos que consume (RabbitMQ)

Cola durable `emparejamiento.eventos`, ligada al intercambio `camello.eventos`:

| Routing key | Efecto | Idempotencia |
| --- | --- | --- |
| `postulacion.aceptada` | Ocupa el horario del estudiante en `bloque_ocupado`. | Tabla `evento_procesado` por `id` del sobre, en la misma transacción. |
| `eleccion.deshecha` | Libera el bloque del trabajo. | Igual. |
| `trabajo.terminado` | Libera el bloque y suma uno en `experiencia` de la categoría. | Igual. |

Si el mismo evento llega dos veces, la segunda no cambia nada. El contrato completo de mensajes está en el [README de microservicios](../README.md).

## Configuración y pruebas

Copiar `.env.example` como `.env`. Si RabbitMQ no está arriba, el servicio arranca igual y reintenta; se puede apagar con `EVENTOS_HABILITADOS=false`.

```powershell
.\mvnw.cmd test
```

Las pruebas usan H2 en modo PostgreSQL, apagan RabbitMQ y simulan Cuentas y Ofertas por HTTP.
