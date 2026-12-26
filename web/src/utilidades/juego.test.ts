import { expect, test } from 'vitest'
import { pedir } from '../api/cliente'
import { contarApariciones, cuadraConCatalogo, RONDAS } from './juego'

test('son seis rondas de dos opciones distintas', () => {
  expect(RONDAS).toHaveLength(6)
  for (const [una, otra] of RONDAS) expect(una).not.toBe(otra)
})

test('cada gusto aparece las veces que dice el catálogo', async () => {
  const { gustos } = await pedir('get', '/catalogos')
  const cuenta = contarApariciones(RONDAS)
  for (const { codigo, aparicionesEnElJuego } of gustos) {
    expect(cuenta.get(codigo)).toBe(aparicionesEnElJuego)
  }
  expect(cuadraConCatalogo(RONDAS, gustos)).toBe(true)
})

test('detecta un catálogo que no coincide con las rondas', async () => {
  const { gustos } = await pedir('get', '/catalogos')
  const cambiado = gustos.map((gusto) =>
    gusto.codigo === 'ATENDER' ? { ...gusto, aparicionesEnElJuego: 3 } : gusto,
  )
  expect(cuadraConCatalogo(RONDAS, cambiado)).toBe(false)
  expect(cuadraConCatalogo(RONDAS, gustos.slice(1))).toBe(false)
})
