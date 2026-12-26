import { expect, test } from 'vitest'
import { fechaDeHoy } from './fechas'

test('la fecha de hoy se toma en la hora de Quito', () => {
  // A las 02:00 en Greenwich todavía es el día anterior en Quito (UTC-5).
  expect(fechaDeHoy(new Date('2026-12-25T02:00:00Z'))).toBe('2026-12-24')
  expect(fechaDeHoy(new Date('2026-12-25T12:00:00Z'))).toBe('2026-12-25')
})
