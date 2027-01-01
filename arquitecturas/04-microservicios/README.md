# Microservicios

- **Estado:** Confirmada
- **Responsable:** por asignar
- **Puerto local:** 8084

## La idea

Cada contexto delimitado es un servicio independiente, con su propia base de datos y su propio despliegue. Se comunican por HTTP y por mensajes, y un API Gateway expone el contrato único hacia la web.

## Reglas que debe cumplir

- Un servicio por contexto, con su propia base de datos.
- Ningún servicio lee la base de datos de otro.
- El API Gateway publica el mismo [contrato](../../compartido/contrato/openapi.yaml) en el puerto de esta arquitectura.
- Docker Compose levanta todos los servicios para desarrollo.

## A favor y en contra

| A favor | En contra |
| --- | --- |
| Cada servicio escala y se despliega por separado. | Mucha más infraestructura: red, gateway, mensajería y monitoreo. |

## Diagrama de bajo nivel

Está en [diagrama-bajo-nivel.md](diagrama-bajo-nivel.md).

## Definición de sincronizada

Esta arquitectura está sincronizada cuando pasa el 100 % de las [pruebas de aceptación](../../compartido/pruebas-aceptacion/).

## Servicios de Emparejamiento y Postulaciones (CAM-54)

| Servicio | Puerto | Base propia | Responsabilidad |
| --- | --- | --- | --- |
| Emparejamiento | 8087 | `emparejamiento` | Recomendaciones, guardados, choque de horario y afinidad. Por eventos ocupa y libera el horario del estudiante y suma su experiencia. |
| Postulaciones | 8088 | `postulaciones` | Postulaciones, trabajos y calificaciones. Decide y avisa por eventos. |

Los servicios de Cuentas (8085) y Ofertas (8086) son de CAM-55 (Bruno), y el API Gateway (8084) de CAM-56 (Jhon). Ningún servicio lee la base de otro: se habla por HTTP cuando la respuesta se necesita en el momento (¿existe?, ¿está cerrada?, ¿choca?, ¿cuál es la afinidad?) y por mensajes cuando solo se avisa lo que ya pasó.

Si un servicio HTTP no contesta o responde con error, el cliente devuelve `503 SERVICIO_NO_DISPONIBLE` con el detalle «Intenta de nuevo más tarde». Igual que en el monolito, con Ofertas caído se puede entrar, ver el perfil y calificar; no se puede publicar ni postular.

### Qué pasa al aceptar una postulación

```mermaid
sequenceDiagram
    participant E as Empleador
    participant P as Postulaciones
    participant O as Ofertas
    participant MQ as RabbitMQ
    participant EM as Emparejamiento
    E->>P: PUT /postulaciones/{id}/estado ACEPTADA
    P->>O: GET /v1/interno/ofertas/{id} (¿existe, es mía, sigue publicada?)
    O-->>P: 200 oferta
    P->>EM: GET /v1/interno/emparejamiento/evaluaciones (¿choca?)
    EM-->>P: 200 sin choque
    Note over P: Una transacción local: bloquea las postulaciones del estudiante,<br/>revisa su horario en horario_aceptado, ocupa oferta_aceptada,<br/>marca ACEPTADA, crea el trabajo, guarda su horario<br/>y guarda PostulacionAceptada en evento_saliente (outbox).
    P-->>E: 200 postulación ACEPTADA
    P--)MQ: PostulacionAceptada (routing postulacion.aceptada)
    MQ--)EM: ocupa el horario en bloque_ocupado
    MQ--)O: cierra la oferta (lo implementa CAM-55)
```

Orden de pasos al aceptar:

1. Se consulta Ofertas por HTTP: si no responde, si la oferta no existe o no es del negocio, termina sin cambios (`503`, `404` o `403`).
2. Se consulta Emparejamiento por HTTP para revisar el horario con los datos de ese momento: si no responde, `503` sin cambios; si choca, `409 CHOCA_CON_HORARIO` sin decir con qué choca.
3. En una transacción local de Postulaciones se bloquean de una en una las postulaciones del estudiante (`SELECT ... FOR UPDATE`), se verifica que siga `ENVIADA`, se ocupa la oferta en `oferta_aceptada` (una aceptada por oferta), se revisa en `horario_aceptado` que el estudiante no tenga otro trabajo aceptado que choque con ese turno (`409 CHOCA_CON_HORARIO` si choca), se cambia el estado a `ACEPTADA`, se crea el `trabajo`, se guarda su turno en `horario_aceptado` y se guarda el evento en `evento_saliente`. Todo se confirma o se revierte junto.
4. El publicador de la bandeja de salida manda el evento pendiente a RabbitMQ. Si el broker confirma, lo marca como enviado; si no, queda pendiente, se registra el error y se reintenta. El evento no se pierde aunque RabbitMQ esté caído.
5. Emparejamiento y Ofertas (CAM-55) consumen el evento por sus propias colas.

La revisión en `horario_aceptado` es necesaria porque el evento `PostulacionAceptada` de una aceptación puede tardar en llegar a Emparejamiento (o quedar pendiente mientras RabbitMQ está caído). Si dos negocios aceptan al mismo estudiante en el mismo horario, el bloqueo por estudiante hace que la segunda aceptación espere a que confirme la primera, vea su horario guardado en Postulaciones y responda `409 CHOCA_CON_HORARIO`; nunca se crean dos trabajos que se pisen. Al deshacer la elección se borra el trabajo y, en cascada, su horario; cuando el trabajo termina, su horario deja de contar igual que Emparejamiento libera su horario ocupado.

**Si Ofertas no responde al aceptar:**

```mermaid
sequenceDiagram
    participant E as Empleador
    participant P as Postulaciones
    participant O as Ofertas
    participant MQ as RabbitMQ
    participant EM as Emparejamiento
    E->>P: PUT /postulaciones/{id}/estado ACEPTADA
    P->>O: GET /v1/interno/ofertas/{id}
    O--xP: sin respuesta o 5xx
    P-->>E: 503 SERVICIO_NO_DISPONIBLE («Intenta de nuevo más tarde»)
    Note over P: No cambia la postulación, ni crea trabajo,<br/>ni ocupa la oferta, ni guarda evento. Los datos siguen coherentes.
    E->>P: Reintenta cuando Ofertas vuelve
    P->>O: GET /v1/interno/ofertas/{id}
    O-->>P: 200 oferta PUBLICADA
    P->>EM: GET /v1/interno/emparejamiento/evaluaciones
    EM-->>P: 200 sin choque
    Note over P: Transacción local completa + evento en la bandeja de salida
    P-->>E: 200 ACEPTADA
    P--)MQ: PostulacionAceptada
    MQ--)EM: ocupa el horario (idempotente por id del evento)
    MQ--)O: cuando vuelva, cierra la oferta
```

Lo mismo aplica a deshacer la elección (`EleccionDeshecha`) y a terminar el trabajo (`TrabajoTerminado`): el estado local y el evento se guardan juntos en la transacción local y los demás se enteran por mensaje; nunca hay una transacción repartida entre servicios.

### Eventos de dominio (RabbitMQ)

- Intercambio `camello.eventos`, tipo `topic`, durable. Formato del sobre (versión 1): `{"id":"uuid","tipo":"PostulacionAceptada","version":1,"ocurridoEn":"2026-12-30T15:00:00Z","datos":{...}}`.
- El `id` del sobre es la llave de idempotencia: cada consumidor guarda los ids que procesó en su propia base y, si llega dos veces el mismo, no cambia el resultado. En Emparejamiento es la tabla `evento_procesado`, escrita en la misma transacción que el efecto.
- Postulaciones guarda el evento en `evento_saliente` dentro de la misma transacción local que el cambio de estado y lo publica después (outbox), así que no se pierde si RabbitMQ está caído. Si se publica dos veces el mismo evento, el consumidor lo ignora por el `id`.

| Tipo | Routing key | `datos` | Quién consume |
| --- | --- | --- | --- |
| `PostulacionAceptada` | `postulacion.aceptada` | `postulacionId`, `ofertaId`, `estudianteId`, `trabajoId`, `tituloOferta`, `turno` (`{tipo, dia, fecha, desde, hasta}`), `categoria` | Emparejamiento (ocupa horario); Ofertas CAM-55 (cierra la oferta) |
| `EleccionDeshecha` | `eleccion.deshecha` | `postulacionId`, `ofertaId`, `estudianteId`, `trabajoId` | Emparejamiento (libera horario); Ofertas CAM-55 (reabre la oferta) |
| `TrabajoTerminado` | `trabajo.terminado` | `trabajoId`, `ofertaId`, `estudianteId`, `categoria` | Emparejamiento (libera horario y suma experiencia) |
| `CalificacionesVisibles` | `calificaciones.visibles` | `trabajoId`, `ofertaId`, `estudianteId`, `negocioId`, `periodo` | Cuentas CAM-55 (refresca la nota visible) |

Ejemplo de `PostulacionAceptada`:

```json
{
  "id": "11111111-1111-1111-1111-111111111111",
  "tipo": "PostulacionAceptada",
  "version": 1,
  "ocurridoEn": "2026-12-30T15:00:00Z",
  "datos": {
    "postulacionId": 1,
    "ofertaId": 200,
    "estudianteId": 10,
    "trabajoId": 501,
    "tituloOferta": "Página web de la cafetería",
    "turno": {"tipo": "SEMANAL", "dia": "MARTES", "desde": "14:00", "hasta": "18:00"},
    "categoria": "PAGINAS_WEB"
  }
}
```

Emparejamiento declara la cola durable `emparejamiento.eventos` y la liga a `postulacion.aceptada`, `eleccion.deshecha` y `trabajo.terminado`. Cada consumidor debe tener su propia cola (por ejemplo, Ofertas `ofertas.eventos` ligada a `postulacion.aceptada` y `eleccion.deshecha`) para que todos reciban copia de cada evento.

### Endpoints internos (contrato entre servicios)

No se publican en el gateway; solo se llaman dentro de la red de contenedores.

| Expone | Endpoint | Respuesta | Consume |
| --- | --- | --- | --- |
| Cuentas (CAM-55) | `GET /v1/interno/estudiantes/{id}/perfil` | `{carrera, sector, habilidades[], clases[{dia, desde, hasta, materia}], vecesPorGusto{}}`; `409 PERFIL_INCOMPLETO` si no completó el perfil | Emparejamiento |
| Cuentas (CAM-55) | `GET /v1/interno/estudiantes/{id}/postulante` | `{id, nombre, carrera, semestre, fotoUrl, habilidades[]}` | Postulaciones |
| Cuentas (CAM-55) | `GET /v1/interno/negocios/{id}/direccion` | `{direccion}` | Postulaciones (trabajos) |
| Cuentas (CAM-55) | `GET /v1/interno/cuentas/{id}/rol` | `{rol}` (`ESTUDIANTE` o `EMPLEADOR`) | Postulaciones (calificaciones recibidas) |
| Ofertas (CAM-55) | `GET /v1/interno/ofertas/{id}` | `Oferta` completa; `404` si no existe | Emparejamiento y Postulaciones |
| Ofertas (CAM-55) | `GET /v1/interno/ofertas/publicadas` | lista de `Oferta` en estado `PUBLICADA` | Emparejamiento |
| Ofertas (CAM-55) | `GET /v1/interno/ofertas?ids=1,2,3` | lista de las `Oferta` que existan de esos ids | Postulaciones |
| Ofertas (CAM-55) | `GET /v1/interno/negocios/{id}/ofertas/ids` | ids de todas las ofertas del negocio (publicadas o cerradas) | Postulaciones |
| Emparejamiento (CAM-54) | `GET /v1/interno/emparejamiento/evaluaciones?estudianteId=&ofertaId=` | `{estudianteId, ofertaId, choca, choque: {tipo, con} \| null, afinidad: {habilidades, experiencia, cercania, gustos, total}}` | Postulaciones |
| Postulaciones (CAM-54) | `GET /v1/interno/notas/estudiantes/{id}` | `{promedio, cantidad}` | Cuentas |
| Postulaciones (CAM-54) | `GET /v1/interno/notas/negocios/{id}` | `{promedio, cantidad}` | Cuentas |
| Postulaciones (CAM-54) | `GET /v1/interno/negocios/{id}/estudiantes-que-trabajaron` | `{cantidad}` | Cuentas |

Los endpoints de Cuentas y Ofertas están pendientes de que Bruno implemente CAM-55: este es el contrato que consumen los clientes HTTP de Emparejamiento y Postulaciones y hay que confirmarlo con él antes de fusionar esa tarjeta.

### Levantar todo con un comando (CAM-56)

Necesitas Docker Desktop encendido. Desde esta carpeta:

```powershell
docker compose up -d --build --wait
```

| Qué | Dónde |
| --- | --- |
| Web | `http://localhost:5173` |
| API, por el gateway | `http://localhost:8084/v1` |
| Panel de RabbitMQ | `http://localhost:15672` (usuario y clave de `.env.example`) |

Cada servicio tiene su propia base en su propio contenedor. Solo el gateway, la web y el panel de RabbitMQ se ven desde fuera. El código de ingreso sale con `docker compose logs correo`. Para apagar todo sin perder los datos, usa `docker compose down`.

La tabla con las 29 operaciones y el servicio que atiende cada una está en el [README del gateway](gateway/README.md).

**Pendiente hasta tener Ofertas (CAM-55):** agregar `ofertas` y su base a `compose.yaml`, y el trabajo del CI con las pruebas de aceptación contra el `8084`. Mientras tanto, las rutas de Ofertas responden `503`. Con lo que hay, pasan 10 de los 14 bloques de aceptación; los 4 que faltan necesitan Ofertas.

### Correr y probar en local

- Cada servicio trae su `Dockerfile` (Java 21, jar ejecutable) y su `.env.example`. Las variables compartidas para el Compose de CAM-56 están en [.env.example](.env.example).
- Pruebas automáticas: `.\mvnw.cmd test` dentro de `emparejamiento/` o `postulaciones/`. Usan H2 en modo PostgreSQL, apagan RabbitMQ (`EVENTOS_HABILITADOS=false`), simulan por HTTP a los otros servicios y sustituyen la mensajería por una de prueba; no necesitan Docker ni PostgreSQL local.
- Arranque local con PostgreSQL y RabbitMQ reales: copiar `.env.example` como `.env`, crear una base por servicio (`emparejamiento` y `postulaciones`) y ejecutar `.\mvnw.cmd spring-boot:run`. Emparejamiento escucha en 8087 y Postulaciones en 8088. Ambos arrancan aunque RabbitMQ esté caído y reintentan en segundo plano.
- El CI (`backend`) ejecuta `mvnw test` en cada `pom.xml` bajo `arquitecturas/` y no levanta RabbitMQ; las pruebas de estos servicios no dependen de él.
