# Datos

Aquí viven los datos de ejemplo del proyecto. Todas las arquitecturas cargan los mismos, para que las pruebas y la comparación sean justas.

| Conjunto | Contenido |
| --- | --- |
| Catálogos | 8 carreras, habilidades, categorías, 9 tipos de negocio, gustos y 21 barrios (en `V2__cargar_catalogos.sql` y `V7__completar_catalogos.sql`) |
| Estudiantes | 4 perfiles ficticios con habilidades, 6 elecciones de gustos y 8 bloques de clase |
| Negocios | 4 negocios ficticios con perfil completo y 28 rasgos |
| Ofertas | 20 ofertas (semanales y únicas, publicadas y cerradas), con habilidades y tareas |
| Seguimiento | 8 postulaciones, 3 trabajos (`TERMINADO`, `EN_CURSO`, `POR_EMPEZAR`), 2 calificaciones mutuas, 5 guardadas, 2 bloques ocupados y 4 registros de experiencia |

## Cómo cargarlos

El archivo usa los nombres de tabla del dominio sin esquema, así que cada arquitectura indica dónde están sus tablas. Primero el backend debe haber aplicado sus migraciones.

### Monolítica

Con PostgreSQL en ejecución y las migraciones `V1` a `V7` aplicadas, ejecuta estos comandos desde la raíz del repositorio:

```powershell
docker cp datos/datos-ejemplo.sql camello-monolitica-base-datos-1:/tmp/datos-ejemplo.sql
docker exec camello-monolitica-base-datos-1 psql -U camello -d camello -v ON_ERROR_STOP=1 -f /tmp/datos-ejemplo.sql
```

### Monolito modular

Con el entorno levantado y las migraciones `V1` a `V9` aplicadas (`docker compose up -d --build --wait` en `arquitecturas/02-monolito-modular`), ejecuta desde la raíz del repositorio. El `SET search_path` hace que las tablas se busquen en `modular` (catálogos), `cuentas`, `ofertas`, `postulaciones` y `emparejamiento`:

```powershell
docker compose -f arquitecturas/02-monolito-modular/compose.yaml cp datos/datos-ejemplo.sql base-datos:/tmp/datos-ejemplo.sql
docker compose -f arquitecturas/02-monolito-modular/compose.yaml exec -T base-datos psql -U camello -d camello -v ON_ERROR_STOP=1 -c "SET search_path TO modular, cuentas, ofertas, postulaciones, emparejamiento;" -f /tmp/datos-ejemplo.sql
```

### Hexagonal

Con el entorno levantado y las migraciones aplicadas (`docker compose up -d --build --wait` en `arquitecturas/03-hexagonal`), ejecuta desde la raíz del repositorio. El `SET search_path` hace que las tablas se busquen en `hexagonal_cuentas`, `hexagonal_ofertas`, `hexagonal_emparejamiento` y `hexagonal_postulaciones`, y el segundo archivo copia el horario ocupado a `horario_aceptado` sin duplicar datos al repetirse:

```powershell
docker compose -f arquitecturas/03-hexagonal/compose.yaml cp datos/datos-ejemplo.sql base-datos:/tmp/datos-ejemplo.sql
docker compose -f arquitecturas/03-hexagonal/compose.yaml cp arquitecturas/03-hexagonal/cargar-horario-aceptado.sql base-datos:/tmp/cargar-horario-aceptado.sql
docker compose -f arquitecturas/03-hexagonal/compose.yaml exec -T base-datos psql -U camello -d camello -v ON_ERROR_STOP=1 -c "SET search_path TO hexagonal_cuentas, hexagonal_ofertas, hexagonal_emparejamiento, hexagonal_postulaciones;" -f /tmp/datos-ejemplo.sql -f /tmp/cargar-horario-aceptado.sql
```

Los comandos de las tres arquitecturas usan los valores por defecto de `.env.example`; si cambiaste `BD_USUARIO` o `BD_NOMBRE`, usa esos valores.

## Reglas

- Las personas, los negocios y los correos son inventados.
- Los datos cumplen el [contrato](../compartido/contrato/openapi.yaml).
- Un cambio aquí puede cambiar el resultado de las pruebas, así que va en su propio pull request.

## Estado

Completado al 2026-12-26 en `datos-ejemplo.sql` (`CAM-18`).

- 21 sectores de Quito alrededor de la UCE: 3 base en `V2__cargar_catalogos.sql` (`La Gasca`, `Miraflores`, `La Floresta`) y 18 adicionales en `V7__completar_catalogos.sql` (`CAM-38`).
- Fuente de coordenadas de los 18 sectores adicionales: OpenStreetMap (Nominatim), consultado el 2026-12-26. Distancias `km_desde_uce` calculadas con la fórmula de Haversine respecto a UCE (`-0.1995, -78.5042`).
