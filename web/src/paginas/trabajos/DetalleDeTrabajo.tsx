import { useEffect, useRef, useState } from 'react'
import { Link, useParams } from 'react-router'
import { pedir } from '../../api/cliente'
import { ErrorDeApi } from '../../api/errores'
import type { components } from '../../api/tipos'
import { Boton } from '../../componentes/Boton'
import { Etiqueta } from '../../componentes/Etiqueta'
import { Tarjeta } from '../../componentes/Tarjeta'
import {
  enlaceAMaps,
  formatearDinero,
  formatearKm,
  formatearPago,
  formatearTurno,
  nombreDeCategoria,
  nombreDePago,
  textoDeError,
} from '../../utilidades/formatos'
import { Cargando, ErrorConReintentar } from './estados'
import { FotoOImagen } from './TarjetaDeTrabajo'

type Esquemas = components['schemas']
type Recomendacion = Esquemas['Recomendacion']

const PARTES = [
  { clave: 'habilidades', nombre: 'Habilidades', maximo: 40 },
  { clave: 'experiencia', nombre: 'Experiencia', maximo: 25 },
  { clave: 'cercania', nombre: 'Cercanía', maximo: 20 },
  { clave: 'gustos', nombre: 'Gustos', maximo: 15 },
] as const

/** Las cuatro partes de la afinidad: la altura del arco crece con el puntaje de cada parte. */
export function ArcosDeAfinidad({ afinidad }: { afinidad: Recomendacion['afinidad'] }) {
  return (
    <>
      <p className="afinidad-linea">Va contigo {afinidad.total} de 100</p>
      <ul className="arcos">
        {PARTES.map(({ clave, nombre, maximo }) => {
          const valor = afinidad[clave]
          return (
            <li className="arco" key={clave}>
              <span className="arco-numero">{valor}</span>
              <span className="arco-marco" aria-hidden="true">
                <span
                  className="arco-relleno"
                  style={{ height: `${Math.round((valor / maximo) * 100)}%` }}
                />
              </span>
              <span className="arco-nombre">
                {nombre} <span className="sr-only">: {valor} de {maximo}</span>
              </span>
            </li>
          )
        })}
      </ul>
    </>
  )
}

type Modo = 'walking' | 'bicycling' | 'transit'
const MODOS: { modo: Modo; nombre: string }[] = [
  { modo: 'walking', nombre: 'A pie' },
  { modo: 'bicycling', nombre: 'Bici' },
  { modo: 'transit', nombre: 'Bus' },
]

/** Mapa ilustrado propio: al tocarlo abre Google Maps con la ruta al barrio, sin dirección exacta. */
export function MapaDelBarrio({ barrio }: { barrio: string }) {
  const [modo, setModo] = useState<Modo>('walking')
  return (
    <div className="mapa-bloque">
      <a
        className="mapa-enlace"
        href={enlaceAMaps(barrio, modo)}
        target="_blank"
        rel="noreferrer"
        aria-label={`Abrir en Google Maps la ruta hasta ${barrio}`}
      >
        <svg className="mapa-dibujo" viewBox="0 0 320 170" aria-hidden="true">
          <rect width="320" height="170" fill="#f8f7f3" />
          {Array.from({ length: 7 }, (_, i) => (
            <rect key={`v${i}`} x={18 + i * 46} y="0" width="10" height="170" fill="#e6e3d8" />
          ))}
          {Array.from({ length: 4 }, (_, i) => (
            <rect key={`h${i}`} x="0" y={20 + i * 46} width="320" height="10" fill="#e6e3d8" />
          ))}
          <path d="M70 132 L118 104 L150 88" fill="none" stroke="#b34e2a" strokeWidth="4" strokeDasharray="8 6" />
          <circle cx="150" cy="84" r="16" fill="#dc6d43" />
          <text x="150" y="66" textAnchor="middle" fontSize="13" fontWeight="700" fill="#2e3a50">
            {barrio}
          </text>
          <circle cx="70" cy="132" r="9" fill="#2e3a50" />
          <text x="70" y="152" textAnchor="middle" fontSize="12" fontWeight="700" fill="#2e3a50">
            UCE
          </text>
        </svg>
      </a>
      <div className="modos-mapa" role="group" aria-label="Cómo llegar">
        {MODOS.map(({ modo: valor, nombre }) => (
          <Boton
            key={valor}
            variante={modo === valor ? 'primario' : 'borde'}
            chico
            aria-pressed={modo === valor}
            onClick={() => setModo(valor)}
          >
            {nombre}
          </Boton>
        ))}
      </div>
      <p>La dirección exacta aparece cuando te aceptan.</p>
      <p>
        <a href={enlaceAMaps(barrio, modo)} target="_blank" rel="noreferrer">
          Abrir en Google Maps
        </a>
      </p>
    </div>
  )
}

export function VistaDeDetalle({
  recomendacion,
  kmDesdeUce,
}: {
  recomendacion: Recomendacion
  kmDesdeUce?: number
}) {
  const { oferta, choque, afinidad, cercaDeTuCasa } = recomendacion
  const lugar =
    kmDesdeUce !== undefined ? `${oferta.barrio}, a ${formatearKm(kmDesdeUce)}` : oferta.barrio
  return (
    <>
      <FotoOImagen recomendacion={recomendacion} acotado />
      <h1>{oferta.titulo}</h1>
      <p>
        {formatearTurno(oferta.turno)}
        <br />
        {lugar}
      </p>
      <p className="pago-destacado">{formatearPago(oferta)}</p>
      <p>
        Pago por día: {formatearDinero(oferta.pagoPorDia)} · {nombreDePago(oferta.formaDePago)} ·{' '}
        {nombreDeCategoria(oferta.categoria)}
      </p>
      {cercaDeTuCasa && <Etiqueta tono="tinta">Cerca de tu casa</Etiqueta>}
      {choque && <p className="choque">Choca con {choque.con}</p>}

      <section className="detalle-seccion" aria-label="Tu afinidad con este trabajo">
        <h2>Tu afinidad</h2>
        <ArcosDeAfinidad afinidad={afinidad} />
      </section>

      <section className="detalle-seccion" aria-label="Descripción del trabajo">
        <h2>El trabajo</h2>
        <p>{oferta.descripcion}</p>
        {oferta.tareas && oferta.tareas.length > 0 && (
          <>
            <h2>Qué harías</h2>
            <ul>
              {oferta.tareas.map((tarea) => (
                <li key={tarea}>{tarea}</li>
              ))}
            </ul>
          </>
        )}
        <h2>Habilidades que pide</h2>
        <ul className="lista-etiquetas">
          {oferta.habilidades.map((habilidad) => (
            <li key={habilidad}>
              <Etiqueta tono="arena">{habilidad}</Etiqueta>
            </li>
          ))}
        </ul>
      </section>

      <section className="detalle-seccion" aria-label="Cómo llegar">
        <h2>Cómo llegar</h2>
        <MapaDelBarrio barrio={oferta.barrio} />
      </section>

      <Tarjeta className="detalle-seccion">
        <p>
          <strong>{oferta.nombreNegocio}</strong> · {oferta.barrio}
        </p>
        <p>
          <Link to={`/negocios/${oferta.negocioId}`}>Ver perfil</Link>
        </p>
      </Tarjeta>
    </>
  )
}

export function DetalleDeTrabajo() {
  const { ofertaId } = useParams()
  const id = Number(ofertaId)
  const [recomendacion, setRecomendacion] = useState<Recomendacion | null>(null)
  const [catalogos, setCatalogos] = useState<Esquemas['Catalogos'] | null>(null)
  const [cargando, setCargando] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [perfilIncompleto, setPerfilIncompleto] = useState(false)
  const [noExiste, setNoExiste] = useState(false)
  const [reintentos, setReintentos] = useState(0)
  const secuencia = useRef(0)

  useEffect(() => {
    if (!Number.isInteger(id) || id < 1) {
      setCargando(false)
      setNoExiste(true)
      setError(textoDeError(new ErrorDeApi('NO_EXISTE', 'No encontramos lo que buscas.')))
      return
    }
    const mia = ++secuencia.current
    setCargando(true)
    setError(null)
    setPerfilIncompleto(false)
    setNoExiste(false)
    pedir('get', '/recomendaciones/{ofertaId}', { ruta: { ofertaId: id } })
      .then((respuesta) => {
        if (mia === secuencia.current) setRecomendacion(respuesta)
      })
      .catch((fallo: unknown) => {
        if (mia !== secuencia.current) return
        setError(textoDeError(fallo))
        setPerfilIncompleto(fallo instanceof ErrorDeApi && fallo.codigo === 'PERFIL_INCOMPLETO')
        setNoExiste(fallo instanceof ErrorDeApi && fallo.codigo === 'NO_EXISTE')
      })
      .finally(() => {
        if (mia === secuencia.current) setCargando(false)
      })
  }, [id, reintentos])

  useEffect(() => {
    // Los km salen del catálogo; si no llega, el detalle igual se muestra con el barrio.
    pedir('get', '/catalogos')
      .then(setCatalogos)
      .catch(() => setCatalogos(null))
  }, [])

  const kmDesdeUce = catalogos?.barrios.find((uno) => uno.nombre === recomendacion?.oferta.barrio)?.kmDesdeUce

  return (
    <>
      <p>
        <Link to="/trabajo">← Volver a trabajos</Link>
      </p>
      {cargando && <Cargando texto="Cargando el trabajo…" />}
      {error && (
        <ErrorConReintentar
          mensaje={error}
          alReintentar={noExiste ? undefined : () => setReintentos((n) => n + 1)}
        />
      )}
      {perfilIncompleto && (
        <p>
          <Link to="/perfil">Completar mi perfil</Link>
        </p>
      )}
      {!cargando && !error && recomendacion && (
        <VistaDeDetalle recomendacion={recomendacion} kmDesdeUce={kmDesdeUce} />
      )}
    </>
  )
}
