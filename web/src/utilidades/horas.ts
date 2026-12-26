import type { components } from '../api/tipos'

type Dia = components['schemas']['Dia']

export const DIAS: { codigo: Dia; nombre: string; corto: string }[] = [
  { codigo: 'LUNES', nombre: 'Lunes', corto: 'Lun' },
  { codigo: 'MARTES', nombre: 'Martes', corto: 'Mar' },
  { codigo: 'MIERCOLES', nombre: 'Miércoles', corto: 'Mié' },
  { codigo: 'JUEVES', nombre: 'Jueves', corto: 'Jue' },
  { codigo: 'VIERNES', nombre: 'Viernes', corto: 'Vie' },
  { codigo: 'SABADO', nombre: 'Sábado', corto: 'Sáb' },
  { codigo: 'DOMINGO', nombre: 'Domingo', corto: 'Dom' },
]

/** Las horas que acepta el contrato: en punto o y media, de 00:00 a 23:30. */
export const HORAS = Array.from({ length: 48 }, (_, i) => {
  const hora = String(Math.floor(i / 2)).padStart(2, '0')
  return `${hora}:${i % 2 ? '30' : '00'}`
})

export function aMinutos(hora: string) {
  const [horas, minutos] = hora.split(':').map(Number)
  return horas * 60 + minutos
}

/** «08:00» se lee «8:00». */
export const mostrarHora = (hora: string) => hora.replace(/^0(\d)/, '$1')

export const nombreDelDia = (dia: Dia) => DIAS.find((uno) => uno.codigo === dia)?.nombre ?? dia
