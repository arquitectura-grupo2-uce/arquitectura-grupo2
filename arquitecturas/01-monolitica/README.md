# Monolítica

- **Estado:** Confirmada
- **Responsable:** por asignar
- **Puerto local:** 8081

## La idea

Toda la aplicación es un solo proyecto que se despliega como una sola unidad: controladores, lógica de negocio y acceso a datos viven juntos y comparten una base de datos.

## Reglas que debe cumplir

- Un solo artefacto desplegable y una sola base de datos.
- Sirve como **arquitectura de referencia**: es la primera que se construye y valida el contrato y las pruebas.
- Sin reglas de módulos: es el punto de partida contra el que se comparan las demás.

## A favor y en contra

| A favor | En contra |
| --- | --- |
| Fácil de empezar, probar y desplegar. | Con el tiempo todo queda acoplado: un cambio puede tocar muchas partes. |

## Cómo ejecutarla

Necesitas Docker Desktop y Java 21. Desde esta carpeta, en PowerShell, crea tu archivo de configuración:

```powershell
Copy-Item .env.example .env
```

Cambia la clave en `.env` antes de encender la base por primera vez. Después:

```powershell
docker compose up -d --wait
.\mvnw.cmd spring-boot:run
```

Para comprobar que responde, abre <http://localhost:8081/v1/salud>.

Las pruebas se ejecutan con `.\mvnw.cmd test` y necesitan la base encendida.

Al arrancar, Flyway aplica las migraciones de `src/main/resources/db/migration/` y deja la base lista desde cero. Para revisar los catálogos cargados, abre <http://localhost:8081/v1/catalogos>.

## Diagrama de bajo nivel

Está en [diagrama-bajo-nivel.md](diagrama-bajo-nivel.md).

## Definición de sincronizada

Esta arquitectura está sincronizada cuando pasa el 100 % de las [pruebas de aceptación](../../compartido/pruebas-aceptacion/).
