import { expect, test } from 'vitest'
import { pedir } from './cliente'
import { guardarSesion, leerSesion, marcarPerfilCompleto } from './sesion'

test('completar el perfil conserva el token renovado y no abre sesiones cerradas', async () => {
  const sesion = await pedir('post', '/sesiones', { cuerpo: { correo: 'dani@uce.edu.ec', codigo: '1234' } })
  guardarSesion({ ...sesion, token: 'nuevo', tokenDeRenovacion: 'nuevo', perfilCompleto: false })
  marcarPerfilCompleto()
  expect(leerSesion()).toMatchObject({ token: 'nuevo', tokenDeRenovacion: 'nuevo', perfilCompleto: true })
  guardarSesion(null)
  marcarPerfilCompleto()
  expect(leerSesion()).toBeNull()
})
