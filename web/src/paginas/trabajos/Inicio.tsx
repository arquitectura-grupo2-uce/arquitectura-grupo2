import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router'
import { pedir } from '../../api/cliente'
import { ErrorDeApi } from '../../api/errores'
import type { components } from '../../api/tipos'
import { Boton } from '../../componentes/Boton'
import { Tarjeta } from '../../componentes/Tarjeta'
import { clasesDeUnDia, diasDelMes, fechaISO, trabajosDeUnDia } from '../../utilidades/calendario'
import {
  MESES,
  etiquetaDiaCorta,
  formatearFecha,
  formatearKm,
  formatearPago,
  formatearTurno,
  textoDeError,
} from '../../utilidades/formatos'
import { Cargando, ErrorConReintentar } from './estados'
import { FotoOImagen } from './TarjetaDeTrabajo'
import { ListaDeTrabajos } from './Trabajos'

type Esquemas = components['schemas']
type Recomendacion = Esquemas['Recomendacion']
type Trabajo = Esquemas['Trabajo']
type Clase = Esquemas['Clase']

/** Fila del bloque «Tareas actuales»: los trabajos que aún no terminan. */
export function TareasActuales({ trabajos }: { trabajos: Trabajo[] }) {
  const actuales = trabajos.filter((trabajo) => trabajo.estado !== 'TERMINADO')
  return (
    <section className="inicio-tareas" aria-label="Tareas actuales">
      <h2>Tareas actuales</h2>
      {actuales.length === 0 ? (
        <p>No tienes tareas actuales. Cuando te acepten en un trabajo, aparecerá aquí.</p>
      ) : (
        actuales.map((trabajo) => (
          <div className="fila-tarea" key={trabajo.id}>
            <span className="dia-corto">{etiquetaDiaCorta(trabajo.oferta.turno)}</span>
            <span>
              <span className="titulo-fila">{trabajo.oferta.titulo}</span>
              <br />
              {trabajo.oferta.turno.desde} a {trabajo.oferta.turno.hasta} · {trabajo.oferta.barrio}
            </span>
            <span className="pago-fila">{formatearPago(trabajo.oferta)}</span>
          </div>
        ))
      )}
    </section>
  )
}

/** Vista rápida en ventana: lo justo para decidir si abrir la propuesta completa. */
export function VistaRapida({
  recomendacion,
  kmDesdeUce,
  alCerrar,
}: {
  recomendacion: Recomendacion
  kmDesdeUce?: number
  alCerrar: () => void
}) {
  const { oferta, choque, afinidad } = recomendacion
  const lugar =
    kmDesdeUce !== undefined ? `${oferta.barrio}, a ${formatearKm(kmDesdeUce)}` : oferta.barrio
  const dialogo = useRef<HTMLDialogElement>(null)

  // `showModal()` atrapa el foco y Escape cierra solo; al cerrar vuelve al botón que abrió.
  useEffect(() => {
    dialogo.current?.showModal()
  }, [])

  return (
    <dialog
      ref={dialogo}
      className="vista-rapida-dialogo"
      aria-label={oferta.titulo}
      onClose={alCerrar}
      onClick={(evento) => {
        if (evento.target === dialogo.current) dialogo.current?.close()
      }}
    >
      <div className="vista-rapida">
        <FotoOImagen recomendacion={recomendacion} />
        <h2>{oferta.titulo}</h2>
        <p>{oferta.descripcion}</p>
        <p>
          {formatearTurno(oferta.turno)}
          <br />
          {lugar}
        </p>
        <p className="pago-destacado">{formatearPago(oferta)}</p>
        <p className="afinidad-linea">Va contigo {afinidad.total} de 100</p>
        {choque && <p className="choque">Choca con {choque.con}</p>}
        <Tarjeta>
          <strong>{oferta.nombreNegocio}</strong>
          <span> · {oferta.barrio}</span>
          <p>
            <Link to={`/negocios/${oferta.negocioId}`}>Ver perfil</Link>
          </p>
        </Tarjeta>
        <p>
          <Link to={`/trabajo/${oferta.id}`}>Ver propuesta en detalle</Link>
        </p>
        <Boton variante="borde" chico autoFocus onClick={() => dialogo.current?.close()}>
          Cerrar
        </Boton>
      </div>
    </dialog>
  )
}

const DIAS_SEMANA = ['lun', 'mar', 'mié', 'jue', 'vie', 'sáb', 'dom']

/** Calendario mensual: días con clase o trabajo, el elegido en tinta y sus bloques debajo. */
export function CalendarioMensual({ clases, trabajos }: { clases: Clase[]; trabajos: Trabajo[] }) {
  const hoy = new Date()
  const [cursor, setCursor] = useState({ anio: hoy.getFullYear(), mes: hoy.getMonth() + 1 })
  const [elegido, setElegido] = useState(() =>
    fechaISO(hoy.getFullYear(), hoy.getMonth() + 1, hoy.getDate()),
  )

  const moverMes = (cantidad: number) =>
    setCursor(({ anio, mes }) => {
      const total = anio * 12 + (mes - 1) + cantidad
      return { anio: Math.floor(total / 12), mes: (total % 12) + 1 }
    })

  const dias = diasDelMes(cursor.anio, cursor.mes)
  // Espacios antes del primer día, contando la semana desde el lunes.
  const [anio0, mes0, dia0] = dias[0].split('-').map(Number)
  const espacios = (new Date(Date.UTC(anio0, mes0 - 1, dia0)).getUTCDay() + 6) % 7

  const clasesDelDia = clasesDeUnDia(elegido, clases)
  const trabajosDelDia = trabajosDeUnDia(elegido, trabajos)

  return (
    <div className="calendario">
      <div className="calendario-cabecera">
        <Boton variante="borde" chico onClick={() => moverMes(-1)} aria-label="Mes anterior">
          Anterior
        </Boton>
        <h3>
          {MESES[cursor.mes - 1]} {cursor.anio}
        </h3>
        <Boton variante="borde" chico onClick={() => moverMes(1)} aria-label="Mes siguiente">
          Siguiente
        </Boton>
      </div>
      <div className="calendario-semana" aria-hidden="true">
        {DIAS_SEMANA.map((dia) => (
          <span key={dia}>{dia}</span>
        ))}
      </div>
      <div className="calendario-dias">
        {Array.from({ length: espacios }, (_, i) => (
          <span key={`vacio-${i}`} />
        ))}
        {dias.map((fecha) => {
          const conEvento =
            clasesDeUnDia(fecha, clases).length > 0 || trabajosDeUnDia(fecha, trabajos).length > 0
          return (
            <button
              key={fecha}
              type="button"
              className={`dia-calendario${conEvento ? ' con-evento' : ''}${fecha === elegido ? ' elegido' : ''}`}
              aria-label={formatearFecha(fecha)}
              aria-pressed={fecha === elegido}
              onClick={() => setElegido(fecha)}
            >
              {Number(fecha.slice(-2))}
            </button>
          )
        })}
      </div>
      <div className="bloques-dia">
        <p>
          <strong>{formatearFecha(elegido)}</strong>
        </p>
        {clasesDelDia.length === 0 && trabajosDelDia.length === 0 && (
          <p>Este día no tienes clases ni trabajos.</p>
        )}
        {clasesDelDia.map((clase, indice) => (
          <div className="bloque-dia-clase" key={`${clase.dia}-${clase.desde}-${indice}`}>
            {clase.materia ?? 'Tu clase'} · {clase.desde} a {clase.hasta}
          </div>
        ))}
        {trabajosDelDia.map((trabajo) => (
          <div className="bloque-dia-trabajo" key={trabajo.id}>
            <Link to={`/trabajo/${trabajo.oferta.id}`}>{trabajo.oferta.titulo}</Link>
            <small>
              {trabajo.oferta.turno.desde} a {trabajo.oferta.turno.hasta} · {trabajo.oferta.barrio}
            </small>
          </div>
        ))}
      </div>
    </div>
  )
}

export function Inicio() {
  const [paginaRec, setPaginaRec] = useState<Esquemas['PaginaDeRecomendaciones'] | null>(null)
  const [catalogos, setCatalogos] = useState<Esquemas['Catalogos'] | null>(null)
  const [trabajos, setTrabajos] = useState<Trabajo[] | null>(null)
  const [clases, setClases] = useState<Clase[] | null>(null)
  const [errorRec, setErrorRec] = useState<string | null>(null)
  const [errorAgenda, setErrorAgenda] = useState<string | null>(null)
  const [perfilIncompleto, setPerfilIncompleto] = useState(false)
  const [vistaRapida, setVistaRapida] = useState<Recomendacion | null>(null)
  const [reintentos, setReintentos] = useState(0)

  useEffect(() => {
    setErrorRec(null)
    setErrorAgenda(null)
    setPerfilIncompleto(false)
    pedir('get', '/recomendaciones', { consulta: { pagina: 0 } })
      .then(setPaginaRec)
      .catch((fallo: unknown) => {
        setErrorRec(textoDeError(fallo))
        setPerfilIncompleto(fallo instanceof ErrorDeApi && fallo.codigo === 'PERFIL_INCOMPLETO')
      })
    pedir('get', '/catalogos')
      .then(setCatalogos)
      .catch(() => setCatalogos(null))
    pedir('get', '/trabajos')
      .then(setTrabajos)
      .catch((fallo: unknown) => setErrorAgenda(textoDeError(fallo)))
    pedir('get', '/estudiantes/yo')
      .then((estudiante) => setClases(estudiante.perfil?.clases ?? []))
      .catch((fallo: unknown) => setErrorAgenda(textoDeError(fallo)))
  }, [reintentos])

  const reintentar = () => setReintentos((n) => n + 1)
  const kmDe = (barrio: string) => catalogos?.barrios.find((uno) => uno.nombre === barrio)?.kmDesdeUce

  return (
    <>
      <h1>Inicio</h1>

      <section aria-label="Tus tareas actuales">
        {trabajos && <TareasActuales trabajos={trabajos} />}
        {!trabajos && !errorAgenda && <Cargando texto="Cargando tus tareas…" />}
        {!trabajos && errorAgenda && <ErrorConReintentar mensaje={errorAgenda} alReintentar={reintentar} />}
      </section>

      <section aria-label="Trabajos que van contigo">
        <h2>Trabajos para ti</h2>
        {!paginaRec && !errorRec && <Cargando texto="Cargando trabajos…" />}
        {errorRec && <ErrorConReintentar mensaje={errorRec} alReintentar={reintentar} />}
        {perfilIncompleto && (
          <p>
            <Link to="/perfil">Completar mi perfil</Link>
          </p>
        )}
        {paginaRec && (
          <ListaDeTrabajos pagina={paginaRec} catalogos={catalogos} alVistaRapida={setVistaRapida} />
        )}
      </section>

      {vistaRapida && (
        <VistaRapida
          recomendacion={vistaRapida}
          kmDesdeUce={kmDe(vistaRapida.oferta.barrio)}
          alCerrar={() => setVistaRapida(null)}
        />
      )}

      <details className="calendario-desplegable">
        <summary>Calendario</summary>
        {errorAgenda && !trabajos && (
          <ErrorConReintentar mensaje={errorAgenda} alReintentar={reintentar} />
        )}
        {errorAgenda && trabajos && clases === null && (
          <ErrorConReintentar mensaje={errorAgenda} alReintentar={reintentar} />
        )}
        {clases && trabajos && <CalendarioMensual clases={clases} trabajos={trabajos} />}
        {!clases && !errorAgenda && <Cargando texto="Cargando tu calendario…" />}
      </details>
    </>
  )
}
