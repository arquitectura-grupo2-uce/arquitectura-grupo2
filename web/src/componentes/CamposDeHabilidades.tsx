import { useState } from 'react'
import { MAXIMO_DE_HABILIDADES, MINIMO_DE_HABILIDADES } from '../validadores/perfil'
import { Boton } from './Boton'
import { Campo } from './Campo'

interface Props {
  valor: string[]
  onChange: (valor: string[]) => void
  /** Las habilidades de la carrera en GET /catalogos. */
  sugerencias: string[]
  error?: string
}

const igual = (una: string, otra: string) => una.trim().toLowerCase() === otra.trim().toLowerCase()

/** Elegir de las sugeridas o escribir otras, de 2 a 15. También lo usa Mi perfil. */
export function CamposDeHabilidades({ valor, onChange, sugerencias, error }: Props) {
  const [nueva, setNueva] = useState('')
  const tiene = (habilidad: string) => valor.some((una) => igual(una, habilidad))
  const lleno = valor.length >= MAXIMO_DE_HABILIDADES
  const propias = valor.filter((una) => !sugerencias.some((sugerida) => igual(sugerida, una)))

  const alternar = (habilidad: string) =>
    onChange(tiene(habilidad) ? valor.filter((una) => !igual(una, habilidad)) : [...valor, habilidad])

  function agregar() {
    const texto = nueva.trim()
    if (texto && !tiene(texto) && !lleno) onChange([...valor, texto])
    setNueva('')
  }

  return (
    <div className="grupo-de-campos">
      {sugerencias.length > 0 && (
        <fieldset className="chips">
          <legend>Sugeridas para tu carrera</legend>
          {sugerencias.map((habilidad) => (
            <button
              key={habilidad}
              type="button"
              className="chip"
              aria-pressed={tiene(habilidad)}
              disabled={lleno && !tiene(habilidad)}
              onClick={() => alternar(habilidad)}
            >
              {habilidad}
            </button>
          ))}
        </fieldset>
      )}
      {propias.length > 0 && (
        <fieldset className="chips">
          <legend>Agregadas por ti</legend>
          {propias.map((habilidad) => (
            <button
              key={habilidad}
              type="button"
              className="chip"
              aria-pressed="true"
              aria-label={`Quitar ${habilidad}`}
              onClick={() => alternar(habilidad)}
            >
              {habilidad} <span aria-hidden="true">×</span>
            </button>
          ))}
        </fieldset>
      )}
      <div className="agregar">
        <Campo
          etiqueta="Otra habilidad"
          value={nueva}
          maxLength={24}
          disabled={lleno}
          onChange={(evento) => setNueva(evento.target.value)}
          onKeyDown={(evento) => {
            // Enter agrega la habilidad en vez de pasar al siguiente paso.
            if (evento.key === 'Enter') {
              evento.preventDefault()
              agregar()
            }
          }}
        />
        <Boton variante="borde" chico onClick={agregar} disabled={lleno}>
          Agregar
        </Boton>
      </div>
      <p className="ayuda" aria-live="polite">
        {valor.length} de {MAXIMO_DE_HABILIDADES}. Elige al menos {MINIMO_DE_HABILIDADES}.
      </p>
      {error && (
        <p className="campo-error" role="alert">
          {error}
        </p>
      )}
    </div>
  )
}
