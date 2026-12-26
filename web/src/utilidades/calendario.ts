import type { components } from '../api/tipos'

type Esquemas = components['schemas']
type Clase = Esquemas['Clase']
type Trabajo = Esquemas['Trabajo']
type Dia = Esquemas['Dia']

// Índices de `getUTCDay`: 0 es domingo.
const DIAS: Dia[] = ['DOMINGO', 'LUNES', 'MARTES', 'MIERCOLES', 'JUEVES', 'VIERNES', 'SABADO']

/** El día de la semana de una fecha `AAAA-MM-DD`, sin correrse por la zona horaria. */
export function diaDeLaSemana(fechaISO: string): Dia {
  const [anio, mes, dia] = fechaISO.split('-').map(Number)
  return DIAS[new Date(Date.UTC(anio, mes - 1, dia)).getUTCDay()]
}

/** `AAAA-MM-DD` con ceros a la izquierda, para comparar con las fechas del contrato. */
export function fechaISO(anio: number, mes: number, dia: number): string {
  return `${anio}-${String(mes).padStart(2, '0')}-${String(dia).padStart(2, '0')}`
}

/** Todas las fechas del mes (mes de 1 a 12), en orden. */
export function diasDelMes(anio: number, mes: number): string[] {
  const total = new Date(Date.UTC(anio, mes, 0)).getUTCDate()
  return Array.from({ length: total }, (_, indice) => fechaISO(anio, mes, indice + 1))
}

/** Las clases de esa fecha: las clases son semanales, así que manda el día de la semana. */
export function clasesDeUnDia(fecha: string, clases: Clase[]): Clase[] {
  const dia = diaDeLaSemana(fecha)
  return clases.filter((clase) => clase.dia === dia)
}

/**
 * Los trabajos de esa fecha. Un turno semanal ocurre cada semana ese día;
 * uno de un solo día, solo en su fecha. Es la misma comparación del choque.
 * Un semanal ya terminado no se repite; el de un solo día queda en su fecha.
 */
export function trabajosDeUnDia(fecha: string, trabajos: Trabajo[]): Trabajo[] {
  const dia = diaDeLaSemana(fecha)
  return trabajos.filter((trabajo) => {
    const turno = trabajo.oferta.turno
    return turno.tipo === 'SEMANAL'
      ? trabajo.estado !== 'TERMINADO' && turno.dia === dia
      : turno.fecha === fecha
  })
}
