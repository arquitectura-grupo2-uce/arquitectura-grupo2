import { renderToStaticMarkup } from 'react-dom/server'
import { MemoryRouter } from 'react-router'
import { expect, test } from 'vitest'
import { pedir } from '../api/cliente'
import { guardarSesion } from '../api/sesion'
import { menus } from '../plantillas/menus'
import { Rutas } from './Rutas'

const abrir = (ruta: string) =>
  renderToStaticMarkup(
    <MemoryRouter initialEntries={[ruta]}>
      <Rutas />
    </MemoryRouter>,
  )

test('sin sesión se ve la entrada en cualquier dirección', () => {
  expect(abrir('/trabajo')).toContain('Busco camello')
})

test.each([
  ['ESTUDIANTE', 'dani@uce.edu.ec', 'Aceptados', 'Postulantes'],
  ['EMPLEADOR', 'raul@elportal.example', 'Postulantes', 'Aceptados'],
] as const)('%s ve su menú y cada opción abre una página', async (rol, correo, propia, ajena) => {
  guardarSesion(await pedir('post', '/sesiones', { cuerpo: { correo, codigo: '1234' } }))
  for (const { ruta } of menus[rol]) {
    const pagina = abrir(ruta)
    expect(pagina).toContain('<h1>')
    expect(pagina).toContain(propia)
    expect(pagina).not.toContain(ajena)
  }
})

test('un estudiante con perfil incompleto siempre abre crear perfil', async () => {
  const sesion = await pedir('post', '/sesiones', {
    cuerpo: { correo: 'dani@uce.edu.ec', codigo: '1234' },
  })
  guardarSesion({ ...sesion, perfilCompleto: false })
  for (const ruta of ['/', '/trabajo', '/perfil']) {
    const pagina = abrir(ruta)
    expect(pagina).toContain('Paso 1 de 5')
    expect(pagina).not.toContain('Aceptados')
  }
  guardarSesion({ ...sesion, perfilCompleto: true })
  expect(abrir('/')).toContain('Aceptados')
})

test('un empleador con perfil incompleto entra a su menú sin pasar por crear perfil', async () => {
  const sesion = await pedir('post', '/sesiones', {
    cuerpo: { correo: 'raul@elportal.example', codigo: '1234' },
  })
  guardarSesion({ ...sesion, perfilCompleto: false })
  const pagina = abrir('/')
  expect(pagina).toContain('Postulantes')
  expect(pagina).not.toContain('Paso 1 de 5')
})
