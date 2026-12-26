import { useState } from 'react'
import type { components } from '../../api/tipos'
import { RONDAS } from '../../utilidades/juego'

type Gusto = components['schemas']['Gusto']

interface Props {
  valor: (Gusto | null)[]
  onChange: (valor: (Gusto | null)[]) => void
  error?: string
}

// shortcut: solo «Arreglar algo dañado» está confirmada en el Figma; las otras frases son provisionales, cambiarlas al ver sus pantallas.
const FRASES: Record<Gusto, string> = {
  ARREGLAR: 'Arreglar algo dañado',
  ENSENAR: 'Explicar o dar clases',
  CREAR: 'Diseñar o crear contenido',
  ORGANIZAR: 'Ordenar datos o archivos',
  ATENDER: 'Atender y ayudar a personas',
}

function DibujoDeGusto({ gusto }: { gusto: Gusto }) {
  return (
    <svg className="dibujo-gusto" viewBox="0 0 120 84" aria-hidden="true">
      <rect x="14" y="64" width="92" height="6" rx="3" fill="var(--tinta)" />
      <rect x="26" y="70" width="6" height="12" fill="var(--tinta)" />
      <rect x="88" y="70" width="6" height="12" fill="var(--tinta)" />
      {gusto === 'ARREGLAR' && (
        <>
          <rect x="28" y="18" width="46" height="34" rx="4" fill="var(--tinta)" />
          <rect x="33" y="23" width="36" height="24" rx="2" fill="var(--blanco)" />
          <path
            d="M38 40L46 31L53 37L64 26"
            fill="none"
            stroke="var(--terracota)"
            strokeWidth="3"
            strokeLinecap="round"
            strokeLinejoin="round"
          />
          <rect x="46" y="52" width="10" height="12" fill="var(--tinta)" />
          <rect x="78" y="24" width="16" height="40" rx="3" fill="var(--terracota)" />
          <rect x="82" y="30" width="8" height="3" rx="1.5" fill="var(--blanco)" />
          <rect x="82" y="37" width="8" height="3" rx="1.5" fill="var(--blanco)" />
        </>
      )}
      {gusto === 'ENSENAR' && (
        <>
          <rect x="24" y="16" width="72" height="42" rx="4" fill="var(--tinta)" />
          <rect x="30" y="22" width="60" height="30" rx="2" fill="var(--blanco)" />
          <path
            d="M38 33H62M38 42H54"
            stroke="var(--tinta)"
            strokeWidth="3"
            strokeLinecap="round"
          />
          <circle cx="75" cy="37" r="7" fill="var(--terracota)" />
          <rect x="46" y="58" width="28" height="6" rx="2" fill="var(--terracota)" />
        </>
      )}
      {gusto === 'CREAR' && (
        <>
          <rect x="30" y="24" width="52" height="34" rx="6" fill="var(--tinta)" />
          <rect x="44" y="18" width="24" height="8" rx="3" fill="var(--tinta)" />
          <circle cx="56" cy="41" r="11" fill="var(--blanco)" />
          <circle cx="56" cy="41" r="6" fill="var(--terracota)" />
          <rect x="86" y="38" width="14" height="26" rx="3" fill="var(--terracota)" />
          <rect x="86" y="42" width="14" height="4" fill="var(--blanco)" />
        </>
      )}
      {gusto === 'ORGANIZAR' && (
        <>
          <rect x="26" y="22" width="32" height="42" rx="4" fill="var(--blanco)" stroke="var(--tinta)" strokeWidth="3" />
          <path
            d="M34 34H50M34 43H50M34 52H44"
            stroke="var(--terracota)"
            strokeWidth="3"
            strokeLinecap="round"
          />
          <rect x="64" y="32" width="12" height="32" rx="3" fill="var(--terracota)" />
          <rect x="80" y="20" width="14" height="44" rx="3" fill="var(--tinta)" />
        </>
      )}
      {gusto === 'ATENDER' && (
        <>
          <circle cx="48" cy="30" r="10" fill="var(--tinta)" />
          <path d="M32 64C32 51 40 44 48 44C56 44 64 51 64 64Z" fill="var(--terracota)" />
          <rect x="70" y="38" width="22" height="20" rx="4" fill="var(--blanco)" stroke="var(--tinta)" strokeWidth="3" />
          <path d="M92 43H96C98 43 99 45 99 47C99 49 98 51 96 51H92" fill="none" stroke="var(--tinta)" strokeWidth="3" />
          <rect x="70" y="58" width="22" height="6" rx="2" fill="var(--tinta)" />
        </>
      )}
    </svg>
  )
}

export function JuegoDeGustos({ valor, onChange, error }: Props) {
  const primeraPendiente = valor.findIndex((eleccion) => eleccion === null)
  const [ronda, setRonda] = useState(primeraPendiente === -1 ? 0 : primeraPendiente)

  const [opcionA, opcionB] = RONDAS[ronda]
  const elegida = valor[ronda]
  const respondidas = valor.filter(Boolean).length

  function elegir(gusto: Gusto) {
    const siguientes = [...valor]
    siguientes[ronda] = gusto
    onChange(siguientes)
    if (ronda < RONDAS.length - 1) setRonda(ronda + 1)
  }

  return (
    <div className="grupo-de-campos">
      <div className="juego-cabecera">
        <p className="ayuda" aria-live="polite">
          Ronda {ronda + 1} de {RONDAS.length} · {respondidas} de {RONDAS.length} respondidas
        </p>
      </div>

      <div className="cartas-juego" role="group" aria-label={`Ronda ${ronda + 1} de ${RONDAS.length}`}>
        {[opcionA, opcionB].map((gusto) => (
          <button
            key={gusto}
            type="button"
            className="carta-gusto"
            aria-pressed={elegida === gusto}
            onClick={() => elegir(gusto)}
          >
            <span className="carta-gusto-arco">
              <DibujoDeGusto gusto={gusto} />
            </span>
            <span className="carta-gusto-frase">{FRASES[gusto]}</span>
          </button>
        ))}
      </div>

      <nav className="rondas-navegacion" aria-label="Rondas del juego">
        {RONDAS.map((_, indice) => (
          <button
            key={indice}
            type="button"
            className={`ronda-punto ${indice === ronda ? 'actual' : ''} ${valor[indice] ? 'hecha' : ''}`}
            aria-label={`Ronda ${indice + 1}${valor[indice] ? ', respondida' : ''}`}
            aria-current={indice === ronda ? 'step' : undefined}
            onClick={() => setRonda(indice)}
          >
            {indice + 1}
          </button>
        ))}
      </nav>

      {error && (
        <p className="campo-error" role="alert">
          {error}
        </p>
      )}
    </div>
  )
}
