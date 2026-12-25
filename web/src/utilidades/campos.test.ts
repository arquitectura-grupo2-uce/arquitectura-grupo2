import { expect, test } from 'vitest'
import { erroresPorCampo } from './campos'

test('cada error del contrato marca su campo, también los de listas', () => {
  const errores = erroresPorCampo([
    { campo: 'correo', mensaje: 'Usa tu correo @uce.edu.ec' },
    { campo: 'clases[2].hasta', mensaje: 'Termina antes de empezar' },
    { campo: 'clases[3].desde', mensaje: 'Otro error de clases' },
  ])
  expect(errores).toEqual({ correo: 'Usa tu correo @uce.edu.ec', clases: 'Termina antes de empezar' })
})

test('sin campos no hay errores', () => {
  expect(erroresPorCampo([])).toEqual({})
})
