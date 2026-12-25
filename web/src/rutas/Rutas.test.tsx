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

test('las rutas de CAM-21 abren sus páginas', async () => {
  guardarSesion(await pedir('post', '/sesiones', { cuerpo: { correo: 'dani@uce.edu.ec', codigo: '1234' } }))
  expect(abrir('/')).toContain('Inicio')
  expect(abrir('/trabajo')).toContain('Trabajo')
  expect(abrir('/trabajo/1')).toContain('Cargando el trabajo')
  expect(abrir('/negocios/1')).toContain('Cargando el negocio')
})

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
