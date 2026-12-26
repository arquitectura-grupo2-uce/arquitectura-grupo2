import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router'
import { pedir } from '../../api/cliente'
import { ErrorDeApi } from '../../api/errores'
import type { components } from '../../api/tipos'
import { Boton } from '../../componentes/Boton'
import { Campo } from '../../componentes/Campo'
import { Tarjeta } from '../../componentes/Tarjeta'
import { textoDeError } from '../../utilidades/formatos'
import { Cargando, ErrorConReintentar, Vacio } from './estados'
import { TarjetaDeTrabajo } from './TarjetaDeTrabajo'

type Esquemas = components['schemas']
type Pagina = Esquemas['PaginaDeRecomendaciones']
type Catalogos = Esquemas['Catalogos']
type Recomendacion = Esquemas['Recomendacion']

/** La lista, tal cual llegó del servidor: sin reordenar ni recalcular nada. */
export function ListaDeTrabajos({
  pagina,
  catalogos,
  alVistaRapida,
}: {
  pagina: Pagina
  catalogos: Catalogos | null
  alVistaRapida?: (recomendacion: Recomendacion) => void
}) {
  if (pagina.elementos.length === 0) {
    return (
      <Tarjeta>
        <Vacio>No hay trabajos con estos filtros. Prueba quitando alguno.</Vacio>
      </Tarjeta>
    )
  }
  const kmDe = (barrio: string) => catalogos?.barrios.find((uno) => uno.nombre === barrio)?.kmDesdeUce
  return (
    <div className="lista-trabajos">
      {pagina.elementos.map((recomendacion) => (
        <TarjetaDeTrabajo
          key={recomendacion.oferta.id}
          recomendacion={recomendacion}
          kmDesdeUce={kmDe(recomendacion.oferta.barrio)}
          alVistaRapida={alVistaRapida}
        />
      ))}
    </div>
  )
}

export function Trabajos() {
  const [texto, setTexto] = useState('')
  const [textoBuscado, setTextoBuscado] = useState('')
  const [soloCaben, setSoloCaben] = useState(false)
  const [deMiCarrera, setDeMiCarrera] = useState(false)
  const [pagina, setPagina] = useState(0)
  const [datos, setDatos] = useState<Pagina | null>(null)
  const [catalogos, setCatalogos] = useState<Catalogos | null>(null)
  const [cargando, setCargando] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [perfilIncompleto, setPerfilIncompleto] = useState(false)
  const [reintentos, setReintentos] = useState(0)
  // Cada búsqueda lleva su número: una respuesta vieja no pisa a una más nueva.
  const secuencia = useRef(0)

  // Se espera 300 ms tras la última tecla antes de pedir.
  useEffect(() => {
    const temporizador = setTimeout(() => setTextoBuscado(texto.trim()), 300)
    return () => clearTimeout(temporizador)
  }, [texto])

  useEffect(() => {
    const mia = ++secuencia.current
    setCargando(true)
    setError(null)
    setPerfilIncompleto(false)
    pedir('get', '/recomendaciones', {
      consulta: {
        ...(textoBuscado ? { texto: textoBuscado } : {}),
        soloCaben,
        deMiCarrera,
        pagina,
      },
    })
      .then((respuesta) => {
        if (mia === secuencia.current) setDatos(respuesta)
      })
      .catch((fallo: unknown) => {
        if (mia !== secuencia.current) return
        setError(textoDeError(fallo))
        setPerfilIncompleto(fallo instanceof ErrorDeApi && fallo.codigo === 'PERFIL_INCOMPLETO')
      })
      .finally(() => {
        if (mia === secuencia.current) setCargando(false)
      })
  }, [textoBuscado, soloCaben, deMiCarrera, pagina, reintentos])

  useEffect(() => {
    // Los km y los nombres salen del catálogo; si no llega, la lista igual se muestra.
    pedir('get', '/catalogos')
      .then(setCatalogos)
      .catch(() => setCatalogos(null))
  }, [])

  const totalPaginas = datos ? Math.max(1, Math.ceil(datos.total / datos.tamano)) : 1

  return (
    <>
      <h1>Trabajo</h1>
      <form
        className="filtros"
        onSubmit={(evento) => evento.preventDefault()}
        aria-label="Buscar y filtrar trabajos"
      >
        <Campo
          etiqueta="Buscar por título, barrio o negocio"
          type="search"
          value={texto}
          onChange={(evento) => {
            setTexto(evento.target.value)
            setPagina(0)
          }}
          placeholder="Ejemplo: librería"
        />
        <label className="casilla">
          <input
            type="checkbox"
            checked={soloCaben}
            onChange={(evento) => {
              setSoloCaben(evento.target.checked)
              setPagina(0)
            }}
          />
          Solo los que caben en mi semana
        </label>
        <label className="casilla">
          <input
            type="checkbox"
            checked={deMiCarrera}
            onChange={(evento) => {
              setDeMiCarrera(evento.target.checked)
              setPagina(0)
            }}
          />
          Solo los de mi carrera
        </label>
      </form>

      {cargando && !datos && <Cargando texto="Cargando trabajos…" />}
      {error && (
        <ErrorConReintentar mensaje={error} alReintentar={() => setReintentos((n) => n + 1)} />
      )}
      {datos && <ListaDeTrabajos pagina={datos} catalogos={catalogos} />}

      {datos && datos.total > datos.tamano && (
        <div className="paginacion">
          <Boton variante="borde" chico disabled={pagina === 0} onClick={() => setPagina(pagina - 1)}>
            Anterior
          </Boton>
          <span aria-live="polite">
            Página {pagina + 1} de {totalPaginas}
          </span>
          <Boton
            variante="borde"
            chico
            disabled={pagina + 1 >= totalPaginas}
            onClick={() => setPagina(pagina + 1)}
          >
            Siguiente
          </Boton>
        </div>
      )}

      {perfilIncompleto && (
        <p>
          <Link to="/perfil">Completar mi perfil</Link>
        </p>
      )}
    </>
  )
}
