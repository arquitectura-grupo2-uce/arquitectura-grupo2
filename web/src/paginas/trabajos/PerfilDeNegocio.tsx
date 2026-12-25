import { useEffect, useRef, useState } from 'react'
import { useParams } from 'react-router'
import { pedir } from '../../api/cliente'
import { ErrorDeApi } from '../../api/errores'
import type { components } from '../../api/tipos'
import { Etiqueta } from '../../componentes/Etiqueta'
import { Icono } from '../../componentes/Icono'
import { formatearFecha, formatearNota, nombreDeEstilo, nombreDePromesa, nombreDeRevision, textoDeError } from '../../utilidades/formatos'
import { Cargando, ErrorConReintentar } from './estados'

type Esquemas = components['schemas']
type Negocio = Esquemas['Negocio']

/** El perfil público de un negocio: nota, estilos, promesas y seguridad. Sin dirección exacta. */
export function VistaDeNegocio({ negocio }: { negocio: Negocio }) {
  const { seguridad, nota } = negocio
  const filasSeguridad = [
    {
      etiqueta: 'Correo',
      estado: seguridad.correoVerificado ? 'Confirmado' : 'Sin confirmar',
      lista: seguridad.correoVerificado,
    },
    { etiqueta: 'Identidad', estado: nombreDeRevision(seguridad.identidad), lista: seguridad.identidad === 'REVISADA' },
    { etiqueta: 'Dirección', estado: nombreDeRevision(seguridad.direccion), lista: seguridad.direccion === 'REVISADA' },
  ]
  return (
    <>
      {negocio.fotoUrl && <img className="foto-negocio" src={negocio.fotoUrl} alt="" />}
      <h1>{negocio.nombreNegocio}</h1>
      <p>
        {negocio.tipo} · {negocio.barrio}
      </p>
      <section className="detalle-seccion" aria-label="Nota del negocio">
        <h2>Su nota</h2>
        <p>
          {formatearNota(nota)}
          {nota.promedio !== null && ` · ${nota.cantidad} ${nota.cantidad === 1 ? 'nota' : 'notas'}`}
        </p>
        <p>Responsable: {negocio.responsable}</p>
        <p>En camello desde el {formatearFecha(negocio.desde)}</p>
        <p>
          Estudiantes que trabajaron aquí:{' '}
          {negocio.estudiantesQueTrabajaron === 1
            ? '1 estudiante'
            : `${negocio.estudiantesQueTrabajaron} estudiantes`}
        </p>
      </section>

      <section className="detalle-seccion" aria-label="Qué busca y cómo es trabajar ahí">
        <h2>Busca ayuda en</h2>
        <ul className="lista-etiquetas">
          {negocio.buscaAyudaEn.map((habilidad) => (
            <li key={habilidad}>
              <Etiqueta tono="arena">{habilidad}</Etiqueta>
            </li>
          ))}
        </ul>
        <h2>Cómo es trabajar ahí</h2>
        <ul className="lista-etiquetas">
          {negocio.estilos.map((estilo) => (
            <li key={estilo}>
              <Etiqueta tono="arena">{nombreDeEstilo(estilo)}</Etiqueta>
            </li>
          ))}
        </ul>
        {negocio.promesas.length > 0 && (
          <>
            <h2>Sus promesas</h2>
            <ul className="lista-etiquetas">
              {negocio.promesas.map((promesa) => (
                <li key={promesa}>
                  <Etiqueta tono="arena">{nombreDePromesa(promesa)}</Etiqueta>
                </li>
              ))}
            </ul>
          </>
        )}
      </section>

      <section className="detalle-seccion" aria-label="Seguridad del negocio">
        <h2>Seguridad</h2>
        <div className="dato-seguridad">
          {filasSeguridad.map((fila) => (
            <p className="seguridad-fila" key={fila.etiqueta}>
              {fila.lista && (
                <span className="visto" aria-hidden="true">
                  <Icono trazo="M4 12L9 17L20 6" />
                </span>
              )}
              <span>{fila.etiqueta}</span>
              <span className="seguridad-estado">{fila.estado}</span>
            </p>
          ))}
        </div>
      </section>
    </>
  )
}

export function PerfilDeNegocio() {
  const { negocioId } = useParams()
  const id = Number(negocioId)
  const [negocio, setNegocio] = useState<Negocio | null>(null)
  const [cargando, setCargando] = useState(true)
  const [error, setError] = useState<string | null>(null)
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
    setNoExiste(false)
    pedir('get', '/negocios/{negocioId}', { ruta: { negocioId: id } })
      .then((respuesta) => {
        if (mia === secuencia.current) setNegocio(respuesta)
      })
      .catch((fallo: unknown) => {
        if (mia !== secuencia.current) return
        setError(textoDeError(fallo))
        setNoExiste(fallo instanceof ErrorDeApi && fallo.codigo === 'NO_EXISTE')
      })
      .finally(() => {
        if (mia === secuencia.current) setCargando(false)
      })
  }, [id, reintentos])

  return (
    <>
      {(!negocio || cargando || error) && <h1>Negocio</h1>}
      {cargando && <Cargando texto="Cargando el negocio…" />}
      {error && (
        <ErrorConReintentar
          mensaje={error}
          alReintentar={noExiste ? undefined : () => setReintentos((n) => n + 1)}
        />
      )}
      {!cargando && !error && negocio && <VistaDeNegocio negocio={negocio} />}
    </>
  )
}
