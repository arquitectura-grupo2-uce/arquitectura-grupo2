import { expect, test } from 'vitest'
import { chocan, validarClases } from './horario'

const clase = (desde: string, hasta: string, dia = 'LUNES' as const) => ({ dia, desde, hasta })

test('tocar el borde no es cruce', () => {
  expect(chocan(clase('08:00', '10:00'), clase('10:00', '12:00'))).toBe(false)
  expect(chocan(clase('08:00', '10:30'), clase('10:00', '12:00'))).toBe(true)
  expect(chocan(clase('09:00', '10:00'), clase('08:00', '12:00'))).toBe(true)
})

test('días distintos no chocan', () => {
  expect(chocan(clase('08:00', '10:00'), { dia: 'MARTES', desde: '08:00', hasta: '10:00' })).toBe(false)
})

test('un horario sin clases o sin cruces es válido', () => {
  expect(validarClases([])).toBeNull()
  expect(validarClases([clase('08:00', '10:00'), clase('10:00', '11:30')])).toBeNull()
})

test('las horas van en punto o y media', () => {
  expect(validarClases([clase('08:15', '10:00')])).toBe('Usa horas en punto o y media.')
  expect(validarClases([clase('24:00', '10:00')])).toBe('Usa horas en punto o y media.')
})

test('desde va antes de hasta', () => {
  expect(validarClases([clase('10:00', '10:00')])).toBe(
    'El lunes, la clase de 10:00 a 10:00 debe empezar antes de terminar.',
  )
})

test('dos clases que se cruzan se nombran por su materia', () => {
  const clases = [
    { ...clase('09:00', '11:00'), materia: 'Programación Web' },
    { ...clase('10:00', '12:00'), materia: 'Redes' },
  ]
  expect(validarClases(clases)).toBe('El lunes, Programación Web se cruza con Redes.')
})

test('hay un máximo de 40 clases', () => {
  const dias = ['LUNES', 'MARTES', 'MIERCOLES', 'JUEVES', 'VIERNES', 'SABADO', 'DOMINGO'] as const
  const muchas = Array.from({ length: 41 }, (_, i) => ({
    dia: dias[i % 7],
    desde: `${String(Math.floor(i / 7) * 2).padStart(2, '0')}:00`,
    hasta: `${String(Math.floor(i / 7) * 2 + 1).padStart(2, '0')}:00`,
  }))
  expect(validarClases(muchas.slice(0, 40))).toBeNull()
  expect(validarClases(muchas)).toBe('Puedes registrar hasta 40 clases.')
})
