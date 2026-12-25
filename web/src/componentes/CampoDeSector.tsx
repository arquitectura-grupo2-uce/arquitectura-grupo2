import { useId } from 'react'
import { Etiqueta } from './Etiqueta'

interface Props {
  /** null quiere decir que prefiere no decirlo. */
  valor: string | null
  onChange: (valor: string | null) => void
  /** Nombres de los barrios de GET /catalogos. */
  barrios: string[]
  error?: string
}

/** Sector donde vive: opcional y privado. También lo usa Mi perfil. */
export function CampoDeSector({ valor, onChange, barrios, error }: Props) {
  const id = useId()
  const descripcion = error ? `${id}-ayuda ${id}-error` : `${id}-ayuda`

  return (
    <div className="campo">
      <label htmlFor={id}>
        Sector donde vives <Etiqueta tono="clara">Solo tú lo ves</Etiqueta>
      </label>
      <select
        id={id}
        value={valor ?? ''}
        aria-describedby={descripcion}
        aria-invalid={error ? true : undefined}
        onChange={(evento) => onChange(evento.target.value || null)}
      >
        <option value="">Prefiero no decirlo</option>
        {barrios.map((barrio) => (
          <option key={barrio} value={barrio}>
            {barrio}
          </option>
        ))}
      </select>
      <p id={`${id}-ayuda`} className="ayuda">
        Es opcional. Sirve para avisarte qué trabajos quedan cerca de tu casa.
      </p>
      {error && (
        <p id={`${id}-error`} className="campo-error" role="alert">
          {error}
        </p>
      )}
    </div>
  )
}
