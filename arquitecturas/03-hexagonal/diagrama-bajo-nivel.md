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
            PS_POS{{"<b>Puertos de salida</b><br>PostulacionRepositorio, TrabajoRepositorio<br>CalificacionRepositorio, NotaRepositorio, Transaccion<br>GestionDeOfertas, ConsultaDeParticipantes"}}
            PE_POS --- UC_POS
            UC_POS --> PS_POS
        end

        DOM["<b>Dominio puro (dominio.*)</b><br>emparejamiento: EvaluadorDeOfertas, CalculadoraDeAfinidad, Choque, Semana<br>postulaciones: Postulacion, Trabajo, Calificacion, EstadoDePostulacion<br>ofertas, cuentas, catalogos, errores"]
        UC_EMP --> DOM
        UC_POS --> DOM
        UC_POS -. usa puertos internos .-> PE_EMP
    end

    subgraph SAL["Adaptadores de salida y paquetes heredados"]
        direction TB
        subgraph JDBC["Convertidos (adaptador.salida.persistencia)"]
            direction TB
            J_EMP["OcupacionRepositorioJdbc<br>ExperienciaRepositorioJdbc<br>GuardadosRepositorioJdbc"]
            J_POS["PostulacionRepositorioJdbc, TrabajoRepositorioJdbc<br>CalificacionRepositorioJdbc, NotaRepositorioJdbc<br>TransaccionSpring"]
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
            OFE["ofertas<br>OfertaControlador, OfertaServicio, OfertaRepositorio"]
            CUE["cuentas<br>Cuenta/Estudiante/Negocio/Sesion, ConsultaDeCuentasServicio"]
            CAT["catalogos<br>CatalogoControlador, CatalogoServicio, CatalogoRepositorio"]
            SIS["sistema<br>SaludControlador"]
        end
    end

    BD[("PostgreSQL (puerto 5434)<br>esquema hexagonal")]

    RC --> PE_EMP
    PC --> PE_POS
    TC --> PE_POS
    CUE -. consulta notas .-> HNA
    CUE -. consulta notas .-> NEA
    HNA --> PE_POS
    NEA --> PE_POS

    J_EMP -. implementa .-> PS_EMP
    J_POS -. implementa .-> PS_POS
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

    J_EMP --> BD
    J_POS --> BD
    OFE --> BD
    CUE --> BD
    CAT --> BD

    classDef heredado stroke-dasharray: 5 5;
    class HNA,NEA,COF,GOF,CCU,CPA,CCA,OFE,CUE,CAT,SIS heredado;
```

- **Lo convertido (línea continua):** `dominio`, `aplicacion`, `adaptador.entrada.web`, `adaptador.salida.persistencia` y `configuracion` (`ConfiguracionDeEmparejamiento`, `ConfiguracionDePostulaciones`).
- **Lo heredado y puentes temporales (línea punteada):** `catalogos`, `cuentas` y `ofertas` siguen con estructura monolítica; `adaptador.salida.heredado` y `adaptador.entrada.heredado` los conectan sin romper las fronteras del núcleo hasta CAM-51.
- Todas las dependencias del núcleo apuntan hacia adentro: `dominio` no importa Spring ni JDBC.
