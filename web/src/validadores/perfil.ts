import type { components } from '../api/tipos'

type Gusto = components['schemas']['Gusto']

export interface DatosDeCarrera {
  carrera: string
  semestre: number | null
  fechaNacimiento: string
}

export const MINIMO_DE_HABILIDADES = 2
export const MAXIMO_DE_HABILIDADES = 15
export const RONDAS_DEL_JUEGO = 6

/** `hoy` va como AAAA-MM-DD, así la regla no depende del reloj. */
export function validarCarrera(datos: DatosDeCarrera, carreras: string[], hoy: string) {
  const errores: Partial<Record<keyof DatosDeCarrera, string>> = {}
  if (!carreras.includes(datos.carrera)) errores.carrera = 'Elige tu carrera.'
  const { semestre } = datos
  if (semestre === null || !Number.isInteger(semestre) || semestre < 1 || semestre > 10) {
    errores.semestre = 'El semestre va del 1 al 10.'
  }
  if (!/^\d{4}-\d{2}-\d{2}$/.test(datos.fechaNacimiento)) {
    errores.fechaNacimiento = 'Escribe tu fecha de nacimiento.'
  } else if (datos.fechaNacimiento > hoy) {
    errores.fechaNacimiento = 'La fecha no puede ser futura.'
  }
  return errores
}

export function validarHabilidades(habilidades: string[]): string | null {
  if (habilidades.length < MINIMO_DE_HABILIDADES) return `Elige al menos ${MINIMO_DE_HABILIDADES} habilidades.`
  if (habilidades.length > MAXIMO_DE_HABILIDADES) return `Puedes elegir hasta ${MAXIMO_DE_HABILIDADES} habilidades.`
  if (habilidades.some((una) => una.trim().length < 2 || una.trim().length > 24)) {
    return 'Cada habilidad lleva de 2 a 24 letras.'
  }
  const distintas = new Set(habilidades.map((una) => una.trim().toLowerCase()))
  if (distintas.size !== habilidades.length) return 'No repitas habilidades.'
  return null
}

export function validarElecciones(elecciones: (Gusto | null)[]): string | null {
  const completas = elecciones.length === RONDAS_DEL_JUEGO && elecciones.every(Boolean)
  return completas ? null : `Elige una carta en cada una de las ${RONDAS_DEL_JUEGO} rondas.`
}

/** El sector es opcional: null quiere decir que prefiere no decirlo. */
export function validarSector(sector: string | null, barrios: string[]): string | null {
  return sector === null || barrios.includes(sector) ? null : 'Elige un sector de la lista.'
}
