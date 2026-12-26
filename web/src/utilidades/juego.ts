import type { components } from '../api/tipos'

type Gusto = components['schemas']['Gusto']
type Catalogos = components['schemas']['Catalogos']

export type Ronda = readonly [Gusto, Gusto]

// shortcut: pares provisionales, cambiarlos al ver las pantallas del Figma.
export const RONDAS: readonly Ronda[] = [
  ['ARREGLAR', 'ENSENAR'],
  ['CREAR', 'ORGANIZAR'],
  ['ATENDER', 'ARREGLAR'],
  ['ORGANIZAR', 'ENSENAR'],
  ['ARREGLAR', 'CREAR'],
  ['ORGANIZAR', 'ATENDER'],
]

export function contarApariciones(rondas: readonly Ronda[]) {
  const cuenta = new Map<Gusto, number>()
  for (const gusto of rondas.flat()) cuenta.set(gusto, (cuenta.get(gusto) ?? 0) + 1)
  return cuenta
}

/**
 * La afinidad divide las veces que se eligió un gusto entre las veces que aparece en el
 * juego según el catálogo. Si las rondas no coinciden con el catálogo, ese cálculo miente.
 */
export function cuadraConCatalogo(rondas: readonly Ronda[], gustos: Catalogos['gustos']) {
  const cuenta = contarApariciones(rondas)
  return (
    cuenta.size === gustos.length &&
    gustos.every(({ codigo, aparicionesEnElJuego }) => cuenta.get(codigo) === aparicionesEnElJuego)
  )
}
