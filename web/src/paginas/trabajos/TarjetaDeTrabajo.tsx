import { Link } from 'react-router'
import type { components } from '../../api/tipos'
import { Boton } from '../../componentes/Boton'
import { Icono } from '../../componentes/Icono'
import {
  formatearKm,
  formatearPago,
  formatearTurno,
  nombreDeCategoria,
} from '../../utilidades/formatos'

type Esquemas = components['schemas']
type Recomendacion = Esquemas['Recomendacion']
type Categoria = Esquemas['Categoria']

// Un trazo por categoría: se usa cuando la oferta no trae foto.
const TRAZOS: Record<Categoria, string> = {
  SOPORTE_TECNICO: 'M3 5H17V15H3ZM3 15L17 15M7 12L10 8L12 10L14 7M16 8H21V18H16Z',
  PAGINAS_WEB: 'M4 5H20V19H4ZM4 9H20M7 16L10 13L12 15L15 12',
  ENSENANZA: 'M12 4L3 8L12 12L21 8ZM6 10V16C6 18 18 18 18 16V10M12 12V18',
  DATOS: 'M5 4H19V20H5ZM8 8H16M8 12H16M8 16H13',
  FOTO_Y_REDES: 'M4 8H20V19H4ZM9 8L10 5H14L15 8M12 10A3.5 3.5 0 1 0 12 17A3.5 3.5 0 0 0 12 10',
  BIBLIOTECA: 'M6 4H18V20H6ZM6 4L9 20M12 4V20M18 4L15 20',
  INVENTARIO: 'M4 7H20V20H4ZM4 7L7 4H17L20 7M9 12V16M12 12V16M15 12V16',
  AUDIO: 'M5 10V14M9 7V17M13 4V20M17 8V16M21 11V13',
  ATENCION_AL_PUBLICO: 'M9 11A3.5 3.5 0 1 0 9 4A3.5 3.5 0 0 0 9 11ZM3 20A6 6 0 0 1 15 20M17 5A3.5 3.5 0 0 1 21 9M18 15A6 6 0 0 1 21 20',
}

export function DibujoDeCategoria({
  categoria,
  atenuado,
  acotado,
}: {
  categoria: Categoria
  atenuado?: boolean
  acotado?: boolean
}) {
  return (
    <div
      className={`dibujo-categoria ${atenuado ? 'dibujo-atenuado' : ''} ${acotado ? 'dibujo-acotado' : ''}`}
      aria-hidden="true"
    >
      <Icono trazo={TRAZOS[categoria]} />
    </div>
  )
}

export function FotoOImagen({ recomendacion, acotado }: { recomendacion: Recomendacion; acotado?: boolean }) {
  const { oferta } = recomendacion
  if (oferta.fotoUrl) {
    return <img className="foto-oferta" src={oferta.fotoUrl} alt="" />
  }
  return (
    <DibujoDeCategoria categoria={oferta.categoria} atenuado={recomendacion.choque !== null} acotado={acotado} />
  )
}

interface Props {
  recomendacion: Recomendacion
  /** Km desde la UCE según `GET /catalogos`; si no llegó, solo se muestra el barrio. */
  kmDesdeUce?: number
  alVistaRapida?: (recomendacion: Recomendacion) => void
}

export function TarjetaDeTrabajo({ recomendacion, kmDesdeUce, alVistaRapida }: Props) {
  const { oferta, choque, afinidad } = recomendacion
  const lugar =
    kmDesdeUce !== undefined ? `${oferta.barrio}, a ${formatearKm(kmDesdeUce)}` : oferta.barrio
  return (
    <article className="tarjeta tarjeta-trabajo">
      <FotoOImagen recomendacion={recomendacion} />
      <h3>
        <Link to={`/trabajo/${oferta.id}`}>{oferta.titulo}</Link>
      </h3>
      <p>
        {formatearTurno(oferta.turno)}
        <br />
        {lugar} · {nombreDeCategoria(oferta.categoria)}
      </p>
      <p className="pago-destacado">{formatearPago(oferta)}</p>
      <p className="afinidad-linea">Va contigo {afinidad.total} de 100</p>
      {choque && <p className="choque">Choca con {choque.con}</p>}
      {alVistaRapida && (
        <Boton variante="borde" chico onClick={() => alVistaRapida(recomendacion)}>
          Vista rápida
        </Boton>
      )}
    </article>
  )
}
