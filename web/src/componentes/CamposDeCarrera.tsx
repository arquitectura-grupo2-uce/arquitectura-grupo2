import { useId } from 'react'
import { fechaDeHoy } from '../utilidades/fechas'
import type { DatosDeCarrera } from '../validadores/perfil'
import { Campo } from './Campo'

interface Props {
  valor: DatosDeCarrera
  onChange: (valor: DatosDeCarrera) => void
  /** Nombres de las carreras de GET /catalogos. */
  carreras: string[]
  errores?: Partial<Record<keyof DatosDeCarrera, string>>
  hoy?: string
}

/** Carrera con opciones grandes, semestre y fecha de nacimiento. También lo usa Mi perfil. */
export function CamposDeCarrera({ valor, onChange, carreras, errores = {}, hoy = fechaDeHoy() }: Props) {
  const id = useId()
  const cambiar = (cambio: Partial<DatosDeCarrera>) => onChange({ ...valor, ...cambio })

  return (
    <div className="grupo-de-campos">
      <fieldset
        className="opciones-grandes"
        aria-describedby={errores.carrera ? `${id}-error` : undefined}
      >
        <legend>Carrera</legend>
        {carreras.map((nombre) => (
          <label key={nombre} className={`opcion-grande ${valor.carrera === nombre ? 'elegida' : ''}`}>
            <input
              type="radio"
              className="solo-lector"
              name={`${id}-carrera`}
              checked={valor.carrera === nombre}
              onChange={() => cambiar({ carrera: nombre })}
            />
            {nombre}
          </label>
        ))}
        {errores.carrera && (
          <p id={`${id}-error`} className="campo-error" role="alert">
            {errores.carrera}
          </p>
        )}
      </fieldset>
      <div className="campos-en-fila">
        <Campo
          etiqueta="Semestre"
          type="number"
          inputMode="numeric"
          min={1}
          max={10}
          value={valor.semestre ?? ''}
          onChange={(evento) =>
            cambiar({ semestre: evento.target.value === '' ? null : Number(evento.target.value) })
          }
          error={errores.semestre}
        />
        <Campo
          etiqueta="Fecha de nacimiento"
          type="date"
          max={hoy}
          value={valor.fechaNacimiento}
          onChange={(evento) => cambiar({ fechaNacimiento: evento.target.value })}
          error={errores.fechaNacimiento}
        />
      </div>
    </div>
  )
}
