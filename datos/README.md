# Datos

Aquí viven los datos de ejemplo del proyecto. Todas las arquitecturas cargan los mismos, para que las pruebas y la comparación sean justas.

| Conjunto | Contenido |
| --- | --- |
| Catálogos | Carreras, habilidades, categorías, tipos de negocio, gustos y 3 barrios base (cargados en `V2__cargar_catalogos.sql`) |
| Estudiantes | 4 perfiles ficticios con habilidades, 6 elecciones de gustos y 8 bloques de clase |
| Negocios | 4 negocios ficticios con perfil completo y 16 rasgos |
| Ofertas | 20 ofertas (semanales y únicas, publicadas y cerradas), con habilidades y tareas |
| Seguimiento | 8 postulaciones, 3 trabajos (`TERMINADO`, `EN_CURSO`, `POR_EMPEZAR`), 2 calificaciones mutuas, 5 guardadas, 2 bloques ocupados y 4 registros de experiencia |

## Cómo cargarlos

Con PostgreSQL en ejecución y las migraciones `V1` a `V6` aplicadas, ejecuta un solo comando desde la raíz del repositorio:

```powershell
Get-Content datos\datos-ejemplo.sql -Raw -Encoding UTF8 | docker exec -i camello-db psql -U camello -d camello -v ON_ERROR_STOP=1
```

## Reglas

- Las personas, los negocios y los correos son inventados.
- Los datos cumplen el [contrato](../compartido/contrato/openapi.yaml).
- Un cambio aquí puede cambiar el resultado de las pruebas, así que va en su propio pull request.

## Estado

Completado al 2026-12-26 en `datos-ejemplo.sql` (`CAM-18`).

- 21 sectores de Quito alrededor de la UCE: 3 base en `V2__cargar_catalogos.sql` (`La Gasca`, `Miraflores`, `La Floresta`) y 18 adicionales en `datos-ejemplo.sql`.
- Fuente de coordenadas de los 18 sectores adicionales: OpenStreetMap (Nominatim), consultado el 2026-12-26. Distancias `km_desde_uce` calculadas con la fórmula de Haversine respecto a UCE (`-0.1995, -78.5042`).
