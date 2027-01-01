# API Gateway (CAM-56)

- **Puerto local:** 8084
- **Base propia:** no tiene
- **Prefijo HTTP:** `/v1`

Es la única dirección que conoce la web. Recibe la petición, busca qué servicio la atiende y se la pasa. No tiene reglas de negocio ni revisa la sesión: cada servicio valida el token con el mismo secreto.

## Qué servicio atiende cada operación

| # | Operación | Servicio |
| --- | --- | --- |
| 1 | `GET /salud` | Gateway |
| 2 | `GET /catalogos` | Cuentas |
| 3 | `POST /cuentas` | Cuentas |
| 4 | `POST /codigos` | Cuentas |
| 5 | `POST /sesiones` | Cuentas |
| 6 | `POST /sesiones/renovacion` | Cuentas |
| 7 | `DELETE /sesiones/actual` | Cuentas |
| 8 | `GET /estudiantes/yo` | Cuentas |
| 9 | `PUT /estudiantes/yo` | Cuentas |
| 10 | `GET /negocios/yo` | Cuentas |
| 11 | `PUT /negocios/yo` | Cuentas |
| 12 | `GET /negocios/{negocioId}` | Cuentas |
| 13 | `POST /ofertas` | Ofertas |
| 14 | `GET /ofertas/mias` | Ofertas |
| 15 | `GET /ofertas/{ofertaId}` | Ofertas |
| 16 | `PUT /ofertas/{ofertaId}/foto` | Ofertas |
| 17 | `GET /recomendaciones` | Emparejamiento |
| 18 | `GET /recomendaciones/{ofertaId}` | Emparejamiento |
| 19 | `PUT /guardados/{ofertaId}` | Emparejamiento |
| 20 | `DELETE /guardados/{ofertaId}` | Emparejamiento |
| 21 | `POST /postulaciones` | Postulaciones |
| 22 | `GET /postulaciones/enviadas` | Postulaciones |
| 23 | `GET /postulaciones/recibidas` | Postulaciones |
| 24 | `PUT /postulaciones/{postulacionId}/estado` | Postulaciones |
| 25 | `GET /trabajos` | Postulaciones |
| 26 | `PUT /trabajos/{trabajoId}/estado` | Postulaciones |
| 27 | `GET /trabajos/{trabajoId}/calificaciones` | Postulaciones |
| 28 | `POST /trabajos/{trabajoId}/calificaciones` | Postulaciones |
| 29 | `GET /calificaciones` | Postulaciones |

Las fotos no están en el contrato, pero también pasan por aquí: `/fotos/ofertas/...` va a Ofertas y el resto de `/fotos/...` va a Cuentas. Cada servicio guarda las suyas.

## Qué pasa en cada caso

| Caso | Respuesta |
| --- | --- |
| El servicio contesta, con éxito o con error | La misma respuesta, sin cambios. |
| El servicio está apagado o tarda más de 10 s | `503 SERVICIO_NO_DISPONIBLE`, «Intenta de nuevo más tarde». |
| La ruta no es del contrato o empieza con `/interno` | `404 NO_EXISTE`. Las rutas internas son solo entre servicios. |
| El cuerpo pesa más de 6 MB | `400 DATOS_INVALIDOS`, sin llamar al servicio. |

Si la respuesta tarda, el cambio pudo haberse guardado igual. Por eso el gateway no repite la petición por su cuenta.

## Probar

```powershell
.\mvnw.cmd -B test
```

No necesita Docker: las pruebas encienden un servidor de mentira en el lugar de Cuentas y dejan Ofertas apagado.
