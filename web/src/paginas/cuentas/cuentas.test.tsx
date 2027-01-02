import { renderToStaticMarkup } from 'react-dom/server'
import { afterEach, expect, test } from 'vitest'
import { elegirArquitectura } from '../../api/arquitecturas'
import { pedir } from '../../api/cliente'
import { estado } from '../../api/ejemplos/estado'
import { CampoDeSector } from '../../componentes/CampoDeSector'
import { CamposDeCarrera } from '../../componentes/CamposDeCarrera'
import { CamposDeHabilidades } from '../../componentes/CamposDeHabilidades'
import { CamposDeHorario } from '../../componentes/CamposDeHorario'
import { RONDAS } from '../../utilidades/juego'
import { pasoDeError } from './CrearPerfil'
import { Cuentas } from './Cuentas'
import { Ingreso } from './Ingreso'
import { JuegoDeGustos } from './JuegoDeGustos'
import { armarFormularioDeRegistro, Registro } from './Registro'
import { VentanaDeTerminos } from './VentanaDeTerminos'
import { VerificacionDeCodigo } from './VerificacionDeCodigo'

const estudianteInicial = structuredClone(estado.estudiante)
const empleadorInicial = structuredClone(estado.empleador)

afterEach(() => {
  elegirArquitectura('ejemplos')
  estado.estudiante = structuredClone(estudianteInicial)
  estado.empleador = structuredClone(empleadorInicial)
})

test('en la entrada se elige qué arquitectura responde', () => {
  elegirArquitectura('hexagonal')
  const pagina = renderToStaticMarkup(<Cuentas />)

  expect(pagina).toContain('<option value="hexagonal" selected="">Hexagonal</option>')
  expect(pagina).toContain('Monolito modular')
  expect(pagina).not.toContain('Modo de ejemplo')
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
  expect(pasoDeError({ sector: 'Sector inválido.' })).toBe(0)
  expect(pasoDeError({ habilidades: 'Elige al menos 2.' })).toBe(1)
  expect(pasoDeError({ clases: 'Se cruzan.' })).toBe(2)
  expect(pasoDeError({ elecciones: 'Faltan rondas.' })).toBe(3)
  expect(pasoDeError({ otro: 'Error' })).toBeNull()
})

test('las pantallas de cuentas y campos reutilizables se muestran con sus textos clave', () => {
  const inicio = renderToStaticMarkup(<Cuentas />)
  expect(inicio).toContain('¿Quién eres hoy?')
  expect(inicio).toContain('Estudiante')
  expect(inicio).toContain('Quiero un camello')
  expect(inicio).toContain('Empleador')
  expect(inicio).toContain('Necesito a alguien')
  expect(inicio).toContain('Crear cuenta')

  const ingresoEstudiante = renderToStaticMarkup(
    <Ingreso
      rol="ESTUDIANTE"
      alEnviarCodigo={() => {}}
      alIrARegistro={() => {}}
      alVolver={() => {}}
    />,
  )
  expect(ingresoEstudiante).toContain('Iniciar sesión')
  expect(ingresoEstudiante).toContain('Como estudiante de la Central')
  expect(ingresoEstudiante).toContain('Enviarme un código')
  expect(ingresoEstudiante).not.toContain('cuenta de ejemplo')

  const ingresoEmpleador = renderToStaticMarkup(
    <Ingreso
      rol="EMPLEADOR"
      alEnviarCodigo={() => {}}
      alIrARegistro={() => {}}
      alVolver={() => {}}
    />,
  )
  expect(ingresoEmpleador).toContain('Como empleador')

  const verificarRegistro = renderToStaticMarkup(
    <VerificacionDeCodigo correo="dani@uce.edu.ec" origen="registro" alVolver={() => {}} />,
  )
  expect(verificarRegistro).toContain('Verifica tu correo')
  expect(verificarRegistro).toContain('Enviamos un código a')
  expect(verificarRegistro).toContain('dani@uce.edu.ec')
  expect(verificarRegistro).toContain('Verificar')
  expect(verificarRegistro).not.toContain('prototipo sirve cualquier')

  const verificarIngreso = renderToStaticMarkup(
    <VerificacionDeCodigo correo="dani@uce.edu.ec" origen="ingreso" alVolver={() => {}} />,
  )
  expect(verificarIngreso).toContain('Verifica tu correo')
  expect(verificarIngreso).toContain('Si existe una cuenta con')
  expect(verificarIngreso).toContain('dani@uce.edu.ec')
  expect(verificarIngreso).toContain('enviamos un código de 4 números.')
  expect(verificarIngreso).toContain('Verificar')
  expect(verificarIngreso).not.toContain('Enviamos un código a')

  const registro = renderToStaticMarkup(
    <Registro
      rol="ESTUDIANTE"
      alRegistrar={() => {}}
      alCambiarRol={() => {}}
      alIrAIngreso={() => {}}
    />,
  )
  expect(registro).toContain('Crear cuenta')
  expect(registro).toContain('@uce.edu.ec')
  expect(registro).toContain('Sube tu foto')
  expect(registro).toContain('términos y condiciones')
  expect(registro).toContain('Ya tengo cuenta')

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
  expect(habilidades).toContain('Agrega otra')
  expect(habilidades).toContain('Agregar')

  const horario = renderToStaticMarkup(<CamposDeHorario valor={[]} onChange={() => {}} />)
  expect(horario).toContain('Otras horas o materias')
  expect(horario).toContain('<details class="horario-otras">')
  expect(horario).toContain('Agregar clase')
  expect(horario).toContain('8:00')

  const horarioConError = renderToStaticMarkup(
    <CamposDeHorario valor={[]} onChange={() => {}} error="Revisa tus clases." />,
  )
  expect(horarioConError).toContain('<details class="horario-otras" open="">')

  const juego = renderToStaticMarkup(
    <JuegoDeGustos
      valor={RONDAS.map(() => null)}
      onChange={() => {}}
      ronda={0}
      alCambiarRonda={() => {}}
      alCompletar={() => {}}
      cargando={false}
    />,
  )
  expect(juego).toContain('Sin pensarlo mucho. 1 de 6')
  expect(juego).toContain('Arreglar algo dañado')
  expect(juego).toContain('/dibujos/computadora.svg')
  expect(juego).not.toContain('rondas-navegacion')

  const sector = renderToStaticMarkup(
    <CampoDeSector valor={null} onChange={() => {}} barrios={['La Gasca', 'La Floresta']} />,
  )
  expect(sector).toContain('Solo tú lo ves')
  expect(sector).toContain('Prefiero no decirlo')
})
