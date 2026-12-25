import type { ComponentProps, ReactNode } from 'react'
import type { components } from '../api/tipos'
import { DIAS, HORAS, mostrarHora } from '../utilidades/horas'
import { chocan, MAXIMO_DE_CLASES } from '../validadores/horario'
import { Boton } from './Boton'
import { Campo } from './Campo'

type Clase = components['schemas']['Clase']

interface Props {
  valor: Clase[]
  onChange: (valor: Clase[]) => void
  error?: string
}

// La rejilla del Figma: de lunes a sábado, en bloques de 2 horas.
const DIAS_DE_LA_REJILLA = DIAS.slice(0, 6)
const BLOQUES = ['08:00', '10:00', '12:00', '14:00', '16:00', '18:00'].map((desde) => ({
  desde,
  hasta: `${String(Number(desde.slice(0, 2)) + 2).padStart(2, '0')}:00`,
}))

/** Una materia vacía no se envía: el contrato la tiene como opcional. */
const limpiar = ({ materia, ...resto }: Clase): Clase => (materia ? { ...resto, materia } : resto)

function Selector({ etiqueta, children, ...resto }: { etiqueta: string; children: ReactNode } & ComponentProps<'select'>) {
  return (
    <label className="campo">
      {etiqueta}
      <select {...resto}>{children}</select>
    </label>
  )
}

/**
 * La rejilla marca bloques comunes y la lista admite horas, días y materias distintas.
 * También lo usa Mi perfil.
 */
export function CamposDeHorario({ valor, onChange, error }: Props) {
  // Tocar un bloque ocupado quita las clases que lo cruzan; uno libre agrega esa clase.
  function alternar(bloque: Clase) {
    const ocupado = valor.some((clase) => chocan(clase, bloque))
    onChange(ocupado ? valor.filter((clase) => !chocan(clase, bloque)) : [...valor, bloque])
  }
  const cambiar = (indice: number, cambio: Partial<Clase>) =>
    onChange(valor.map((clase, i) => (i === indice ? limpiar({ ...clase, ...cambio }) : clase)))
  const quitar = (indice: number) => onChange(valor.filter((_, i) => i !== indice))
  const lleno = valor.length >= MAXIMO_DE_CLASES

  return (
    <div className="grupo-de-campos">
      <div className="horario-marco">
        <table className="horario">
        <caption className="solo-lector">Toca un bloque para marcar o quitar una clase</caption>
        <thead>
          <tr>
            <th scope="col">
              <span className="solo-lector">Hora</span>
            </th>
            {DIAS_DE_LA_REJILLA.map(({ codigo, nombre, corto }) => (
              <th key={codigo} scope="col">
                <abbr title={nombre}>{corto}</abbr>
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {BLOQUES.map(({ desde, hasta }) => (
            <tr key={desde}>
              <th scope="row">{mostrarHora(desde)}</th>
              {DIAS_DE_LA_REJILLA.map(({ codigo, nombre }) => {
                const bloque: Clase = { dia: codigo, desde, hasta }
                const ocupado = valor.some((clase) => chocan(clase, bloque))
                return (
                  <td key={codigo}>
                    <button
                      type="button"
                      className="celda"
                      aria-pressed={ocupado}
                      aria-label={`${nombre} de ${mostrarHora(desde)} a ${mostrarHora(hasta)}`}
                      disabled={lleno && !ocupado}
                      onClick={() => alternar(bloque)}
                    />
                  </td>
                )
              })}
            </tr>
          ))}
        </tbody>
        </table>
      </div>

      <p className="ayuda">Si una clase tiene otras horas o quieres poner la materia, escríbela aquí.</p>
      {valor.length > 0 && (
        <ul className="clases">
          {valor.map((clase, indice) => (
            <li key={indice} className="clase">
              <Selector
                etiqueta="Día"
                value={clase.dia}
                onChange={(evento) => cambiar(indice, { dia: evento.target.value as Clase['dia'] })}
              >
                {DIAS.map(({ codigo, nombre }) => (
                  <option key={codigo} value={codigo}>
                    {nombre}
                  </option>
                ))}
              </Selector>
              <Selector
                etiqueta="Desde"
                value={clase.desde}
                onChange={(evento) => cambiar(indice, { desde: evento.target.value })}
              >
                {HORAS.map((hora) => (
                  <option key={hora} value={hora}>
                    {mostrarHora(hora)}
                  </option>
                ))}
              </Selector>
              <Selector
                etiqueta="Hasta"
                value={clase.hasta}
                onChange={(evento) => cambiar(indice, { hasta: evento.target.value })}
              >
                {HORAS.map((hora) => (
                  <option key={hora} value={hora}>
                    {mostrarHora(hora)}
                  </option>
                ))}
              </Selector>
              <Campo
                etiqueta="Materia (opcional)"
                value={clase.materia ?? ''}
                maxLength={60}
                onChange={(evento) => cambiar(indice, { materia: evento.target.value })}
              />
              <Boton variante="borde" chico onClick={() => quitar(indice)}>
                Quitar
              </Boton>
            </li>
          ))}
        </ul>
      )}
      <Boton
        variante="borde"
        chico
        disabled={lleno}
        onClick={() => onChange([...valor, { dia: 'LUNES', desde: '07:00', hasta: '08:00' }])}
      >
        Agregar clase
      </Boton>
      <p className="ayuda">
        {valor.length} {valor.length === 1 ? 'clase' : 'clases'} de {MAXIMO_DE_CLASES} posibles.
      </p>
      {error && (
        <p className="campo-error" role="alert">
          {error}
        </p>
      )}
    </div>
  )
}
