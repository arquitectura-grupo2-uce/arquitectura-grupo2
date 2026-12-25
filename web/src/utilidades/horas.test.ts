import { expect, test } from 'vitest'
import { aMinutos, DIAS, HORAS, mostrarHora, nombreDelDia } from './horas'

test('las horas van en punto o y media, sin pasar de 23:30', () => {
  expect(HORAS).toHaveLength(48)
  expect(HORAS[0]).toBe('00:00')
  expect(HORAS[17]).toBe('08:30')
  expect(HORAS.at(-1)).toBe('23:30')
})

test('aMinutos cuenta desde la medianoche', () => {
  expect(aMinutos('00:00')).toBe(0)
  expect(aMinutos('14:30')).toBe(870)
})

test('mostrarHora quita el cero de adelante', () => {
  expect(mostrarHora('08:00')).toBe('8:00')
  expect(mostrarHora('18:30')).toBe('18:30')
})

test('los días siguen el orden de la semana y tienen nombre', () => {
  expect(DIAS.map((dia) => dia.codigo)[0]).toBe('LUNES')
  expect(nombreDelDia('MIERCOLES')).toBe('Miércoles')
})
