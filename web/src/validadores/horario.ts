import type { components } from '../api/tipos'
import { aMinutos, mostrarHora, nombreDelDia } from '../utilidades/horas'

type Clase = components['schemas']['Clase']
export type Bloque = Pick<Clase, 'dia' | 'desde' | 'hasta'>

export const MAXIMO_DE_CLASES = 40
const HORA = /^([01]\d|2[0-3]):(00|30)$/

/** Regla del contrato: si una termina a las 14:00 y otra empieza a las 14:00, no chocan. */
export function chocan(a: Bloque, b: Bloque) {
  return (
    a.dia === b.dia &&
    aMinutos(a.desde) < aMinutos(b.hasta) &&
    aMinutos(a.hasta) > aMinutos(b.desde)
  )
}

const describir = (clase: Clase) =>
  clase.materia || `la clase de ${mostrarHora(clase.desde)} a ${mostrarHora(clase.hasta)}`

export function validarClases(clases: Clase[]): string | null {
  if (clases.length > MAXIMO_DE_CLASES) return `Puedes registrar hasta ${MAXIMO_DE_CLASES} clases.`
  for (const clase of clases) {
    if (!HORA.test(clase.desde) || !HORA.test(clase.hasta)) return 'Usa horas en punto o y media.'
    if (aMinutos(clase.desde) >= aMinutos(clase.hasta)) {
      return `El ${nombreDelDia(clase.dia).toLowerCase()}, ${describir(clase)} debe empezar antes de terminar.`
    }
    if ((clase.materia?.length ?? 0) > 60) return 'El nombre de la materia admite hasta 60 letras.'
  }
  for (let i = 0; i < clases.length; i++) {
    for (let j = i + 1; j < clases.length; j++) {
      const [una, otra] = [clases[i], clases[j]]
      if (chocan(una, otra)) {
        return `El ${nombreDelDia(una.dia).toLowerCase()}, ${describir(una)} se cruza con ${describir(otra)}.`
      }
    }
  }
  return null
}
