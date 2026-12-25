import { expect, test } from 'vitest'
import { ErrorDeApi } from '../api/errores'
import {
  enlaceAMaps,
  formatearDinero,
  formatearFecha,
  formatearKm,
  formatearNota,
  formatearPago,
  formatearTurno,
  textoDeError,
} from './formatos'

test('el enlace del mapa codifica tildes y espacios y no lleva origen', () => {
  expect(enlaceAMaps('La Floresta')).toBe(
    'https://www.google.com/maps/dir/?api=1&destination=La%20Floresta%2C%20Quito',
  )
  expect(enlaceAMaps('La Gasca', 'walking')).toContain('&travelmode=walking')
  expect(enlaceAMaps('La Gasca')).not.toContain('origin')
})

test('el turno semanal trae el día y de un solo día trae la fecha completa', () => {
  expect(formatearTurno({ tipo: 'SEMANAL', dia: 'MIERCOLES', desde: '14:00', hasta: '17:00' })).toBe(
    'Miércoles, 14:00 a 17:00',
  )
  expect(formatearTurno({ tipo: 'UNICO', fecha: '2027-01-16', desde: '09:00', hasta: '13:00' })).toBe(
    'Sábado, 16 de enero de 2027, 09:00 a 13:00',
  )
})

test('el dinero usa coma decimal y el pago dice al mes o por un día', () => {
  expect(formatearDinero(72)).toBe('$72')
  expect(formatearDinero(15.5)).toBe('$15,5')
  expect(formatearPago({ pagoPorDia: 18, pagoMensualEstimado: 72 })).toBe('$72 al mes')
  expect(formatearPago({ pagoPorDia: 25, pagoMensualEstimado: null })).toBe('$25 por un día')
})

test('los kilómetros y las notas usan coma decimal', () => {
  expect(formatearKm(0.8)).toBe('0,8 km')
  expect(formatearKm(1)).toBe('1 km')
  expect(formatearNota({ promedio: 4.5 })).toBe('4,5 de 5')
  expect(formatearNota({ promedio: null })).toBe('Sin notas todavía')
})

test('la fecha se lee sin correrse de día', () => {
  expect(formatearFecha('2026-10-05')).toBe('5 de octubre de 2026')
})

test('el mensaje del error se elige por el código', () => {
  expect(textoDeError(new ErrorDeApi('PERFIL_INCOMPLETO', 'otro texto'))).toContain('Completa tu perfil')
  expect(textoDeError(new ErrorDeApi('NO_EXISTE', 'otro texto'))).toContain('No encontramos')
  expect(textoDeError(new ErrorDeApi('FALLO_CUALQUIERA' as never, 'Detalle del servidor'))).toBe(
    'Detalle del servidor',
  )
})
