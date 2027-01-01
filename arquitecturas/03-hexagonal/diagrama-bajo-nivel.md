# Bajo nivel: hexagonal

**Pregunta que responde:** ¿cómo protegemos las reglas de la tecnología?

```mermaid
flowchart LR
    subgraph ENT["Adaptadores de entrada"]
        direction TB
        subgraph ENTC["Convertidos (adaptador.entrada.web)"]
            direction TB
            RC["RecomendacionControlador"]
            PC["PostulacionControlador"]
            TC["TrabajoControlador"]
        end
        subgraph ENTH["Puentes heredados (adaptador.entrada.heredado)"]
            direction TB
            HNA["HistorialDelNegocioAdaptador"]
            NEA["NotasDeEstudiantesAdaptador"]
        end
    end

    subgraph HEX["Núcleo hexagonal — Aplicación y Dominio (CAM-50, puerto 8083)"]
        direction TB
        subgraph EMP["aplicacion.emparejamiento"]
            direction TB
            PE_EMP{{"<b>Puertos de entrada</b><br>ConsultarRecomendaciones<br>GuardarOfertas<br>ReservarHorario"}}
            UC_EMP["<b>EmparejamientoServicio</b>"]
            PS_EMP{{"<b>Puertos de salida</b><br>OcupacionRepositorio, ExperienciaRepositorio, GuardadosRepositorio<br>ConsultaDeOfertas, ConsultaDeCuentas, ConsultaDeCatalogos"}}
            PE_EMP --- UC_EMP
            UC_EMP --> PS_EMP
        end

        subgraph POS["aplicacion.postulaciones"]
            direction TB
            PE_POS{{"<b>Puertos de entrada</b><br>Postular, ConsultarPostulaciones, DecidirPostulacion<br>GestionarTrabajos, Calificar, ConsultarNotas"}}
            UC_POS["<b>Casos de uso</b><br>PostulacionServicio<br>TrabajoServicio<br>CalificacionServicio"]
            PS_POS{{"<b>Puertos de salida</b><br>PostulacionRepositorio, TrabajoRepositorio<br>CalificacionRepositorio, NotaRepositorio, HorarioAceptadoRepositorio<br>BandejaDeSalida, Transaccion<br>GestionDeOfertas, ConsultaDeParticipantes"}}
            PE_POS --- UC_POS
            UC_POS --> PS_POS
        end

        DOM["<b>Dominio puro (dominio.*)</b><br>emparejamiento: EvaluadorDeOfertas, CalculadoraDeAfinidad, Choque, Semana<br>postulaciones: Postulacion, Trabajo, Calificacion, EstadoDePostulacion<br>ofertas, cuentas, catalogos, errores"]
        UC_EMP --> DOM
        UC_POS --> DOM
        UC_POS -. usa puertos internos .-> PE_EMP
    end

    subgraph SAL["Adaptadores de salida"]
        direction TB
        subgraph PERS["adaptador.salida.persistencia"]
            direction TB
            SQL_POS["Repositorios JDBC<br>postulaciones, trabajos, calificaciones, notas y horario_aceptado<br>TransaccionSpring"]
            OUTBOX["Bandeja de salida<br>BandejaDeSalidaJdbc y publicador"]
            MON_EMP["Adaptadores MongoDB<br>guardados, bloques y experiencia"]
        end

        subgraph PUENTE["Puentes temporales (adaptador.salida.heredado)"]
            direction TB
            COF["ConsultaDeOfertasHeredada"]
            GOF["GestionDeOfertasHeredada"]
            CCU["ConsultaDeCuentasHeredada"]
            CPA["ConsultaDeParticipantesHeredada"]
            CCA["ConsultaDeCatalogosHeredada"]
        end

        subgraph HER["Heredados del monolito (pendiente CAM-51)"]
            direction TB
            OFE["ofertas<br>OfertaControlador, OfertaServicio<br>OfertaRepositorio (MongoDB) y caché (Redis)"]
            CUE["cuentas<br>Cuenta/Estudiante/Negocio, ConsultaDeCuentasServicio<br>SesionServicio y códigos (Redis)"]
            CAT["catalogos<br>CatalogoControlador, CatalogoServicio<br>CatalogoRepositorio (PostgreSQL)"]
            SIS["sistema<br>SaludControlador"]
        end
    end

    PG[("PostgreSQL 17 · 127.0.0.1:5438<br>base cuentas (usuario cuentas)<br>base postulaciones (usuario postulaciones)")]
    MGO[("MongoDB 8 · 127.0.0.1:27018<br>base ofertas (usuario ofertas)<br>base emparejamiento (usuario emparejamiento)")]
    RDS[("Redis 8 · 127.0.0.1:6380<br>sesiones, códigos y caché<br>bases 0 y 1")]

    RC --> PE_EMP
    PC --> PE_POS
    TC --> PE_POS
    CUE -. consulta notas .-> HNA
    CUE -. consulta notas .-> NEA
    HNA --> PE_POS
    NEA --> PE_POS

    MON_EMP -. implementa .-> PS_EMP
    SQL_POS -. implementa .-> PS_POS
    OUTBOX -. implementa .-> PS_POS
    OUTBOX -. guarda en la misma transacción .-> SQL_POS

    COF -. implementa .-> PS_EMP
    CCU -. implementa .-> PS_EMP
    CCA -. implementa .-> PS_EMP
    GOF -. implementa .-> PS_POS
    CPA -. implementa .-> PS_POS

    COF --> OFE
    GOF --> OFE
    CCU --> CUE
    CPA --> CUE
    CCA --> CAT

    SQL_POS --> PG
    OUTBOX --> PG
    MON_EMP --> MGO
    OFE -- "ofertas:publicadas" --> RDS
    CUE -- "sesion:{id}, sesion:contador, codigo:{cuentaId}" --> RDS
    CUE --> PG
    OFE --> MGO
    CAT --> PG

    classDef heredado stroke-dasharray: 5 5;
    class HNA,NEA,COF,GOF,CCU,CPA,CCA,OFE,CUE,CAT,SIS heredado;
```

- **Lo convertido (línea continua):** `dominio`, `aplicacion`, `adaptador.entrada.web` y `configuracion` (`ConfiguracionDeBasesRelacionales`, `ConfiguracionDeMongo`, `ConfiguracionDeEmparejamiento`, `ConfiguracionDePostulaciones`).
- **Lo heredado y puentes temporales (línea punteada):** `catalogos`, `cuentas` y `ofertas` siguen con estructura monolítica; `adaptador.salida.heredado` y `adaptador.entrada.heredado` los conectan sin romper las fronteras del núcleo hasta CAM-51. Desde CAM-62 sus repositorios ya usan las bases nuevas: `cuentas` y `catalogos` en PostgreSQL `cuentas`, `ofertas` en MongoDB `ofertas`, las sesiones y códigos en Redis y la caché de ofertas publicadas en Redis.
- **Persistencia políglota (CAM-62):** `cuentas` y `catalogos` usan PostgreSQL 17 en la base `cuentas`; `postulaciones` usa PostgreSQL 17 en la base `postulaciones` (con `horario_aceptado`, `evento_saliente` y `TransaccionSpring`); `ofertas` y `emparejamiento` usan MongoDB 8 en sus propias bases; las sesiones, los códigos de ingreso y la caché de ofertas publicadas usan Redis 8. El dominio no conoce ninguno de estos motores: habla solo con puertos.
- **Bandeja de salida:** al aceptar, deshacer o terminar un trabajo, `BandejaDeSalidaJdbc` guarda el evento en `evento_saliente` dentro de la misma transacción local de `postulaciones`; al confirmar lo intenta entregar contra Ofertas y Emparejamiento y, si falla, un `@Scheduled` lo reintenta respetando el orden de creación.
- Todas las dependencias del núcleo apuntan hacia adentro: `dominio` no importa Spring, JDBC, MongoDB, Redis ni Jackson.
