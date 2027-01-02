# Decisiones de arquitectura (ADR)

Un ADR (*Architecture Decision Record*) deja por escrito una decisión importante: el contexto, lo que se decidió, las alternativas y las consecuencias. Así cualquiera puede saber **por qué** el proyecto es como es.

| ADR | Decisión | Estado |
| --- | --- | --- |
| [0001](0001-monorepo.md) | Un solo monorepo para todo el grupo | Aceptada |
| [0002](0002-solo-web.md) | La versión 1 es solo web | Aceptada |
| [0003](0003-contrato-y-pruebas-compartidas.md) | Un contrato de API y unas pruebas compartidas por las siete arquitecturas | Propuesta |
| [0004](0004-mismo-stack-backend.md) | El mismo stack para los siete backends | Propuesta |
| [0005](0005-hexagonal-postgresql-lista-para-migrar.md) | Hexagonal sobre una PostgreSQL con esquemas aislados, lista para migrar por módulo | Propuesta |

## Cómo agregar un ADR

1. Copia [0000-plantilla.md](0000-plantilla.md) con el siguiente número.
2. Escríbelo en una rama `docs/CAM-n-...` y ábrelo como pull request.
3. Se discute en el pull request; cuando el grupo lo aprueba, pasa a **Aceptada**.
4. Un ADR aceptado no se borra: si la decisión cambia, se escribe uno nuevo que lo **reemplaza**.
