import { expect, test } from 'vitest'
import { validarCarrera, validarElecciones, validarHabilidades, validarSector } from './perfil'

const carreras = ['Sistemas de Información', 'Pedagogía']
const hoy = '2026-12-25'

test('carrera del catálogo, semestre del 1 al 10 y fecha que no sea futura', () => {
  const bien = { carrera: 'Pedagogía', semestre: 7, fechaNacimiento: '2004-05-12' }
  expect(validarCarrera(bien, carreras, hoy)).toEqual({})
  expect(validarCarrera({ carrera: 'Medicina', semestre: 11, fechaNacimiento: '' }, carreras, hoy)).toEqual({
    carrera: 'Elige tu carrera.',
    semestre: 'El semestre va del 1 al 10.',
    fechaNacimiento: 'Escribe tu fecha de nacimiento.',
  })
  expect(validarCarrera({ ...bien, semestre: null, fechaNacimiento: '2026-12-26' }, carreras, hoy)).toEqual({
    semestre: 'El semestre va del 1 al 10.',
    fechaNacimiento: 'La fecha no puede ser futura.',
  })
  expect(validarCarrera({ ...bien, semestre: 2.5, fechaNacimiento: hoy }, carreras, hoy)).toEqual({
    semestre: 'El semestre va del 1 al 10.',
  })
})

test('de 2 a 15 habilidades, sin repetir y de 2 a 24 letras', () => {
  expect(validarHabilidades(['Excel', 'Redes'])).toBeNull()
  expect(validarHabilidades(['Excel'])).toBe('Elige al menos 2 habilidades.')
  const dieciseis = Array.from({ length: 16 }, (_, i) => `Habilidad ${i}`)
  expect(validarHabilidades(dieciseis.slice(0, 15))).toBeNull()
  expect(validarHabilidades(dieciseis)).toBe('Puedes elegir hasta 15 habilidades.')
  expect(validarHabilidades(['Excel', 'excel '])).toBe('No repitas habilidades.')
  expect(validarHabilidades(['Excel', 'A'])).toBe('Cada habilidad lleva de 2 a 24 letras.')
  expect(validarHabilidades(['Excel', 'a'.repeat(25)])).toBe('Cada habilidad lleva de 2 a 24 letras.')
})

test('el juego exige exactamente 6 elecciones', () => {
  const seis = ['ARREGLAR', 'CREAR', 'ATENDER', 'ORGANIZAR', 'ARREGLAR', 'ORGANIZAR'] as const
  expect(validarElecciones([...seis])).toBeNull()
  expect(validarElecciones([...seis.slice(0, 5), null])).not.toBeNull()
  expect(validarElecciones([...seis.slice(0, 5)])).not.toBeNull()
})

test('el sector es opcional, pero si se elige sale del catálogo', () => {
  expect(validarSector(null, ['La Gasca'])).toBeNull()
  expect(validarSector('La Gasca', ['La Gasca'])).toBeNull()
  expect(validarSector('Cumbayá', ['La Gasca'])).toBe('Elige un sector de la lista.')
})
