import { renderToStaticMarkup } from 'react-dom/server'
import { afterEach, expect, test } from 'vitest'
import { pedir } from '../../api/cliente'
import { estado } from '../../api/ejemplos/estado'
import { CampoDeSector } from '../../componentes/CampoDeSector'
import { CamposDeCarrera } from '../../componentes/CamposDeCarrera'
import { CamposDeHabilidades } from '../../componentes/CamposDeHabilidades'
import { CamposDeHorario } from '../../componentes/CamposDeHorario'
import { RONDAS } from '../../utilidades/juego'
import { pasoDeError } from './CrearPerfil'
import { Cuentas } from './Cuentas'
import { JuegoDeGustos } from './JuegoDeGustos'
import { armarFormularioDeRegistro, Registro } from './Registro'
import { VentanaDeTerminos } from './VentanaDeTerminos'

const estudianteInicial = structuredClone(estado.estudiante)
const empleadorInicial = structuredClone(estado.empleador)

afterEach(() => {
  estado.estudiante = structuredClone(estudianteInicial)
  estado.empleador = structuredClone(empleadorInicial)
})

const fotoDePrueba = () => new File(['imagen'], 'foto.png', { type: 'image/png' })

test('recorrido completo de estudiante: registro, código y perfil con sector null', async () => {
  const formulario = armarFormularioDeRegistro({
    rol: 'ESTUDIANTE',
    nombre: 'Ana Toapanta',
    correo: 'ana@uce.edu.ec',
    aceptaTerminos: true,
    foto: fotoDePrueba(),
  })
  expect(formulario.get('aceptaTerminos')).toBe('true')
  expect(formulario.get('foto')).toBeInstanceOf(File)

  const cuenta = await pedir('post', '/cuentas', { cuerpo: formulario })
  expect(cuenta.rol).toBe('ESTUDIANTE')
  expect(cuenta.correoVerificado).toBe(false)

  await expect(pedir('post', '/cuentas', { cuerpo: formulario })).rejects.toMatchObject({
    codigo: 'CUENTA_EXISTENTE',
  })

  await pedir('post', '/codigos', { cuerpo: { correo: cuenta.correo } })
  await expect(
    pedir('post', '/sesiones', { cuerpo: { correo: cuenta.correo, codigo: '0000' } }),
  ).rejects.toMatchObject({ codigo: 'CODIGO_INVALIDO' })

  const sesion = await pedir('post', '/sesiones', {
    cuerpo: { correo: cuenta.correo, codigo: '1234' },
  })
  expect(sesion.perfilCompleto).toBe(false)
  expect(sesion.cuenta.correoVerificado).toBe(true)

  const elecciones = RONDAS.map(([primera]) => primera)
  const perfil = {
    carrera: 'Sistemas de Información',
    semestre: 5,
    fechaNacimiento: '2005-03-10',
    habilidades: ['Computadoras', 'Excel'],
    sector: null,
    clases: [{ dia: 'LUNES' as const, desde: '08:00', hasta: '10:00', materia: 'Bases de datos' }],
    elecciones,
  }
  const actualizado = await pedir('put', '/estudiantes/yo', { cuerpo: perfil })
  expect(actualizado.perfil?.sector).toBeNull()
  expect(actualizado.perfil?.elecciones).toEqual(elecciones)

  const consultado = await pedir('get', '/estudiantes/yo')
  expect(consultado.perfil?.sector).toBeNull()

  const siguienteSesion = await pedir('post', '/sesiones', {
    cuerpo: { correo: cuenta.correo, codigo: '4321' },
  })
  expect(siguienteSesion.perfilCompleto).toBe(true)
})

test('un estudiante con correo externo recibe DATOS_INVALIDOS en correo', async () => {
  const formulario = armarFormularioDeRegistro({
    rol: 'ESTUDIANTE',
    nombre: 'Ana Toapanta',
    correo: 'ana@gmail.com',
    aceptaTerminos: true,
    foto: fotoDePrueba(),
  })
  await expect(pedir('post', '/cuentas', { cuerpo: formulario })).rejects.toMatchObject({
    codigo: 'DATOS_INVALIDOS',
    campos: [{ campo: 'correo', mensaje: 'Usa tu correo @uce.edu.ec' }],
  })
})

test('un empleador puede registrarse y entrar', async () => {
  const formulario = armarFormularioDeRegistro({
    rol: 'EMPLEADOR',
    nombre: 'Lucía Vera',
    correo: 'lucia@cafelagasca.example',
    aceptaTerminos: true,
    foto: fotoDePrueba(),
  })
  const cuenta = await pedir('post', '/cuentas', { cuerpo: formulario })
  expect(cuenta.rol).toBe('EMPLEADOR')
  await pedir('post', '/codigos', { cuerpo: { correo: cuenta.correo } })
  const sesion = await pedir('post', '/sesiones', {
    cuerpo: { correo: cuenta.correo, codigo: '1234' },
  })
  expect(sesion.cuenta.rol).toBe('EMPLEADOR')
})

test('pasoDeError ubica el primer paso que debe corregirse', () => {
  expect(pasoDeError({ fechaNacimiento: 'No puede ser futura.' })).toBe(0)
  expect(pasoDeError({ habilidades: 'Elige al menos 2.' })).toBe(1)
  expect(pasoDeError({ clases: 'Se cruzan.' })).toBe(2)
  expect(pasoDeError({ elecciones: 'Faltan rondas.' })).toBe(3)
  expect(pasoDeError({ sector: 'Sector inválido.' })).toBe(4)
  expect(pasoDeError({ otro: 'Error' })).toBeNull()
})

test('las pantallas de cuentas y campos reutilizables se muestran con sus textos clave', () => {
  const inicio = renderToStaticMarkup(<Cuentas />)
  expect(inicio).toContain('Busco camello')
  expect(inicio).toContain('Ofrezco camello')
  expect(inicio).toContain('Ya tengo cuenta, quiero ingresar')

  const registro = renderToStaticMarkup(
    <Registro
      rol="ESTUDIANTE"
      alRegistrar={() => {}}
      alCambiarRol={() => {}}
      alIrAIngreso={() => {}}
      alVolver={() => {}}
    />,
  )
  expect(registro).toContain('@uce.edu.ec')
  expect(registro).toContain('Foto de perfil')
  expect(registro).toContain('términos y condiciones')

  const terminos = renderToStaticMarkup(<VentanaDeTerminos alCerrar={() => {}} alAceptar={() => {}} />)
  expect(terminos).toContain('<dialog')
  expect(terminos).toContain('Solo para la Central')
  expect(terminos).toContain('Las clases van primero')
  expect(terminos).toContain('El pago es entre ustedes')
  expect(terminos).toContain('Trato con respeto')

  const carrera = renderToStaticMarkup(
    <CamposDeCarrera
      valor={{ carrera: 'Pedagogía', semestre: 3, fechaNacimiento: '2004-01-01' }}
      onChange={() => {}}
      carreras={['Sistemas de Información', 'Pedagogía']}
    />,
  )
  expect(carrera).toContain('Sistemas de Información')
  expect(carrera).toContain('Fecha de nacimiento')

  const habilidades = renderToStaticMarkup(
    <CamposDeHabilidades valor={['Excel']} onChange={() => {}} sugerencias={['Excel', 'Redes']} />,
  )
  expect(habilidades).toContain('Otra habilidad')

  const horario = renderToStaticMarkup(<CamposDeHorario valor={[]} onChange={() => {}} />)
  expect(horario).toContain('Agregar clase')
  expect(horario).toContain('8:00')

  const juego = renderToStaticMarkup(
    <JuegoDeGustos valor={RONDAS.map(() => null)} onChange={() => {}} />,
  )
  expect(juego).toContain('Ronda 1 de 6')
  expect(juego).toContain('Arreglar algo dañado')

  const sector = renderToStaticMarkup(
    <CampoDeSector valor={null} onChange={() => {}} barrios={['La Gasca', 'La Floresta']} />,
  )
  expect(sector).toContain('Solo tú lo ves')
  expect(sector).toContain('Prefiero no decirlo')
})
