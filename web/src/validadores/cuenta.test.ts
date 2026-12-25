import { expect, test } from 'vitest'
import {
  MAXIMO_DE_FOTO,
  validarCodigo,
  validarCorreo,
  validarFoto,
  validarNombre,
  validarRegistro,
} from './cuenta'

test('el estudiante solo usa el correo de la Central', () => {
  expect(validarCorreo('dani@uce.edu.ec', 'ESTUDIANTE')).toBeNull()
  expect(validarCorreo('  Dani@UCE.edu.ec ', 'ESTUDIANTE')).toBeNull()
  expect(validarCorreo('dani@gmail.com', 'ESTUDIANTE')).toBe('Usa tu correo @uce.edu.ec')
  expect(validarCorreo('dani@uce.edu.ec.com', 'ESTUDIANTE')).toBe('Usa tu correo @uce.edu.ec')
})

test('el empleador y el ingreso aceptan cualquier correo bien escrito', () => {
  expect(validarCorreo('raul@elportal.example', 'EMPLEADOR')).toBeNull()
  expect(validarCorreo('raul@elportal.example')).toBeNull()
  expect(validarCorreo('')).toBe('Escribe tu correo.')
  expect(validarCorreo('raul@elportal')).toBe('Revisa tu correo.')
  expect(validarCorreo(`${'a'.repeat(115)}@x.com`)).toBe('Revisa tu correo.')
})

test('la foto es JPG o PNG de hasta 5 MB', () => {
  expect(validarFoto({ type: 'image/png', size: 1000 })).toBeNull()
  expect(validarFoto({ type: 'image/jpeg', size: MAXIMO_DE_FOTO })).toBeNull()
  expect(validarFoto({ type: 'image/jpeg', size: MAXIMO_DE_FOTO + 1 })).toBe('La foto pesa más de 5 MB.')
  expect(validarFoto({ type: 'image/gif', size: 1000 })).toBe('La foto debe ser JPG o PNG.')
  expect(validarFoto(null)).toBe('Sube una foto tuya.')
})

test('el nombre lleva de 2 a 80 letras', () => {
  expect(validarNombre('Dani Paredes')).toBeNull()
  expect(validarNombre(' a ')).toBe('Escribe tu nombre y apellido.')
  expect(validarNombre('a'.repeat(81))).toBe('El nombre admite hasta 80 letras.')
})

test('el código tiene 4 números', () => {
  expect(validarCodigo('0421')).toBeNull()
  expect(validarCodigo('421')).not.toBeNull()
  expect(validarCodigo('12a4')).not.toBeNull()
})

test('el registro reúne los errores de cada campo', () => {
  const foto = { type: 'image/png', size: 10 }
  const bien = { rol: 'ESTUDIANTE', nombre: 'Ana Toapanta', correo: 'ana@uce.edu.ec', aceptaTerminos: true, foto } as const
  expect(validarRegistro(bien)).toEqual({})
  expect(validarRegistro({ ...bien, correo: 'ana@gmail.com', aceptaTerminos: false, foto: null })).toEqual({
    correo: 'Usa tu correo @uce.edu.ec',
    foto: 'Sube una foto tuya.',
    aceptaTerminos: 'Acepta los términos para continuar.',
  })
})
