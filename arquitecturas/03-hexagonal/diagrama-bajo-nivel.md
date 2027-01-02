# Bajo nivel: hexagonal

**Pregunta que responde:** ¿cómo protegemos las reglas frente a la tecnología y preparamos la migración de bases?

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

    subgraph HEX["Núcleo hexagonal — Aplicación y Dominio (puerto 8083)"]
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
            PS_POS{{"<b>Puertos de salida</b><br>PostulacionRepositorio, TrabajoRepositorio<br>CalificacionRepositorio, NotaRepositorio, HorarioAceptadoRepositorio<br>BandejaDeSalida, Transaccion (aplicacion.comun)<br>GestionDeOfertas, ConsultaDeParticipantes"}}
            PE_POS --- UC_POS
            UC_POS --> PS_POS
        end

        DOM["<b>Dominio puro (dominio.*)</b><br>emparejamiento, postulaciones, ofertas, cuentas, catalogos, errores"]
        UC_EMP --> DOM
        UC_POS --> DOM
        UC_POS -. usa puertos internos .-> PE_EMP
    end

    subgraph SAL["Adaptadores de salida"]
        direction TB
        subgraph PERS["adaptador.salida.persistencia (*Jdbc)"]
            direction TB
            JDBC_CUE["Cuentas y catálogos JDBC<br>Catalogo, Cuenta, Estudiante, Negocio<br>ConsultaDeCuentas, Codigo, Sesion"]
            JDBC_OFE["Ofertas JDBC<br>OfertaRepositorioJdbc"]
            JDBC_EMP["Emparejamiento JDBC<br>Guardados, Ocupacion, Experiencia"]
            JDBC_POS["Postulaciones JDBC<br>Postulacion, Trabajo, Calificacion, Nota<br>HorarioAceptado y TransaccionSpring"]
            OUTBOX["BandejaDeSalidaJdbc<br>y publicador @Scheduled"]
        end

        subgraph PUENTE["Puentes temporales (adaptador.salida.heredado)"]
            direction TB
            COF["ConsultaDeOfertasHeredada"]
            GOF["GestionDeOfertasHeredada"]
            CCU["ConsultaDeCuentasHeredada"]
            CPA["ConsultaDeParticipantesHeredada"]
            CCA["ConsultaDeCatalogosHeredada"]
        end

        subgraph HER["Módulos pendientes de CAM-51 (solo usan interfaces de repositorio)"]
            direction TB
            OFE["ofertas<br>OfertaControlador, OfertaServicio<br>puerto OfertaRepositorio"]
            CUE["cuentas<br>Cuenta/Estudiante/Negocio/Sesion<br>puertos Cuenta, Estudiante, Negocio, Codigo, Sesion"]
            CAT["catalogos<br>CatalogoControlador, CatalogoServicio<br>puerto CatalogoRepositorio"]
            SIS["sistema<br>SaludControlador"]
        end
    end

    subgraph PG["PostgreSQL 17 · 127.0.0.1:5435 (4 esquemas aislados, sin FK ni JOIN cruzados)"]
        direction TB
        S_CUE[("hexagonal_cuentas<br>catalogos, cuentas, codigo_ingreso, sesion")]
        S_OFE[("hexagonal_ofertas<br>oferta, oferta_habilidad, oferta_tarea")]
        S_EMP[("hexagonal_emparejamiento<br>oferta_guardada, bloque_ocupado, experiencia, trabajo_contado")]
        S_POS[("hexagonal_postulaciones<br>postulacion, trabajo, calificacion, horario_aceptado, evento_saliente")]
    end

    RC --> PE_EMP
    PC --> PE_POS
    TC --> PE_POS
    CUE -. consulta notas .-> HNA
    CUE -. consulta notas .-> NEA
    HNA --> PE_POS
    NEA --> PE_POS

    JDBC_EMP -. implementa .-> PS_EMP
    JDBC_POS -. implementa .-> PS_POS
    OUTBOX -. implementa .-> PS_POS
    OUTBOX -. guarda en la misma transacción .-> JDBC_POS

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

    OFE -. usa interfaz .-> JDBC_OFE
    CUE -. usa interfaces .-> JDBC_CUE
    CAT -. usa interfaz .-> JDBC_CUE

    JDBC_CUE --> S_CUE
    JDBC_OFE --> S_OFE
    JDBC_EMP --> S_EMP
    JDBC_POS --> S_POS
    OUTBOX --> S_POS

    classDef heredado stroke-dasharray: 5 5;
    class HNA,NEA,COF,GOF,CCU,CPA,CCA,OFE,CUE,CAT,SIS heredado;
```

- **Aislamiento de bases:** cada módulo tiene su propio `DataSource`, `JdbcTemplate`, `PlatformTransactionManager`, `TransactionTemplate`, `Flyway` y esquema en `ConfiguracionDeBasesRelacionales` (`camello.datos.prefijo-esquema`: `hexagonal_` en ejecución y `hexagonal_pruebas_` fijo en pruebas, aplicado en `HikariDataSource` y `Flyway`). Una prueba contra `pg_constraint` comprueba que no existe ninguna llave foránea entre esquemas activos.
- **Reglas protegidas con ArchUnit (`DireccionDeDependenciasTest`):** `dominio` y `aplicacion` no conocen infraestructura; fuera de `adaptador.salida.persistencia` y `configuracion` nadie importa `org.springframework.jdbc`, `org.springframework.dao`, `java.sql`, `javax.sql`, `org.flywaydb`, `com.mongodb`, `org.bson` ni `org.springframework.data`; y `catalogos`, `cuentas` y `ofertas` no dependen de `adaptador.salida.persistencia`.
- **Bandeja de salida:** `BandejaDeSalidaJdbc` guarda cada evento en `evento_saliente` dentro de la transacción de `postulaciones` y entrega de forma asíncrona hacia `ofertas` y `emparejamiento`, mientras `postular` y `aceptar` deciden con `postulaciones.tieneAceptada` y `horario_aceptado`.
