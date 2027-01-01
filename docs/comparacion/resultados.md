# Resultados de la comparación

> **En construcción.** Aquí va solo lo que ya medimos. Lo que falta dice «Pendiente» y la tarjeta que lo entrega.

Comparamos las cuatro arquitecturas del sprint 2. Qué se mide y con qué herramienta está en [métricas de comparación](metricas.md).

## Tabla

| Medida | Monolítica | Monolito modular | Hexagonal | Microservicios | Fuente |
| --- | --- | --- | --- | --- | --- |
| Pruebas de aceptación que pasan | 14 de 14 | 14 de 14 | 14 de 14 | Pendiente (CAM-55 y CAM-56) | [1] |
| Backends que hay que desplegar | 1 | 1 | 1 | 5 | [2] |
| Bases de datos | 1 | 1, con un esquema por módulo | 1 | 4 | [2] |
| Contenedores para levantar todo | 4 | 4 | Pendiente (CAM-53) | 12 | [2] |
| Latencia p50 y p95 | Pendiente | Pendiente | Pendiente | Pendiente | CAM-58 |
| Peticiones por segundo | Pendiente | Pendiente | Pendiente | Pendiente | CAM-58 |
| Tiempo de build | Pendiente | Pendiente | Pendiente | Pendiente | CAM-59 |
| Memoria | Pendiente | Pendiente | Pendiente | Pendiente | CAM-59 |
| Tamaño del código | Pendiente | Pendiente | Pendiente | Pendiente | CAM-59 |
| Qué sigue funcionando si se cae la base | Pendiente | Pendiente | Pendiente | Pendiente | CAM-60 |
| Qué sigue funcionando si se cae un servicio | No aplica | No aplica | No aplica | Pendiente | CAM-60 |

**Fuentes**

1. Las [pruebas de aceptación](../../compartido/pruebas-aceptacion/README.md), corridas el 1 de enero de 2027. Son 14 bloques que recorren las 29 operaciones. La monolítica corre en el CI de `dev`. El monolito modular y la hexagonal se corrieron en local, con las ramas de la CAM-47 y la CAM-52.
2. Los `compose.yaml` de cada arquitectura y el [diagrama de microservicios](../../arquitecturas/04-microservicios/diagrama-bajo-nivel.md). En microservicios se cuentan los cuatro servicios, sus cuatro bases, el gateway, RabbitMQ, el correo de prueba y la web.

## Qué encontramos al construirlas

| Arquitectura | Nos ayudó | Nos costó |
| --- | --- | --- |
| Monolítica | Aceptar una postulación cambia la oferta, el trabajo y el horario en una sola transacción: se guarda todo o nada. | Cualquier clase puede usar a cualquier otra, y una consulta puede leer tablas de otro módulo. Nada avisa. |
| Monolito modular | Se despliega igual que el monolito. Las clases privadas de un módulo no se pueden usar desde otro: el código no compila. | Hubo que mover tablas entre esquemas y cambiar las consultas que unían tablas de dos módulos por llamadas a su interfaz. La prueba automática que vigila todas las fronteras todavía falta (CAM-49). |
| Hexagonal | Los casos de uso se prueban sin Docker, con adaptadores en memoria y sin cambiar las reglas. | Más archivos: cada puerto necesita su interfaz y su adaptador. Los de memoria también hay que mantenerlos. |
| Microservicios | Si Ofertas está apagado, los demás siguen y la web recibe un aviso claro. | Ya no hay una sola transacción: se necesitan mensajes, reintentos y cuidar que un mensaje repetido no se aplique dos veces. |

## Conclusión

Pendiente. Se escribe cuando estén las medidas de CAM-58, CAM-59 y CAM-60, para que salga de los datos y no de lo que cada uno prefiera.

Estas son las preguntas que va a responder:

1. ¿La diferencia de velocidad se nota para alguien que usa Camello?
2. ¿Cuánto más cuesta levantar y mantener cada una para un grupo de cuatro?
3. ¿Qué pierde la persona que usa la app cuando algo se cae?
4. ¿Cuál deja crecer a Camello sin empezar de nuevo?
