# Documentación

| Documento | Para qué sirve |
| --- | --- |
| [Visión](vision.md) | Problema, datos, solución, alcance y limitaciones |
| [Ruta](ruta.md) | Las seis fases del proyecto y lo que se entrega en cada una |
| [Lenguaje ubicuo](dominio/lenguaje-ubicuo.md) | Las palabras del negocio que todos usamos igual |
| [Mapa de contextos](dominio/mapa-de-contextos.md) | Los contextos delimitados y cómo se relacionan |
| [Diagramas](diagramas/) | Los nueve diagramas que cada integrante debe poder explicar |
| [Decisiones de arquitectura](adr/) | Registro de decisiones (ADR): qué decidimos y por qué |
| [Métricas de comparación](comparacion/metricas.md) | Cómo vamos a comparar las siete arquitecturas |
| [Resultados de la comparación](comparacion/resultados.md) | La tabla de las cuatro arquitecturas del sprint 2, con lo medido y lo pendiente |

## Metodología: DDD

Diseñamos a partir del negocio, con *Domain-Driven Design*:

1. **Estratégico, primero:** lenguaje ubicuo, subdominios, contextos delimitados y mapa de contextos.
2. **Táctico, después:** dentro de cada contexto, entidades, objetos de valor, agregados, repositorios y eventos de dominio.

Referencias: Eric Evans, *Domain-Driven Design* (2003), el «libro azul»; Vaughn Vernon, *Implementing Domain-Driven Design* (2013), el «libro rojo».
