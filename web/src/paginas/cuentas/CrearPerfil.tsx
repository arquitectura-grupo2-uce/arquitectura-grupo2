import { useState } from 'react'
import { pedir } from '../../api/cliente'
import { ErrorDeApi } from '../../api/errores'
import { guardarSesion, marcarPerfilCompleto, type Sesion } from '../../api/sesion'
import type { components } from '../../api/tipos'
import { Boton } from '../../componentes/Boton'
import { CampoDeSector } from '../../componentes/CampoDeSector'
import { CamposDeCarrera } from '../../componentes/CamposDeCarrera'
import { CamposDeHabilidades } from '../../componentes/CamposDeHabilidades'
import { CamposDeHorario } from '../../componentes/CamposDeHorario'
import { Tarjeta } from '../../componentes/Tarjeta'
import { useCatalogos } from '../../hooks/useCatalogos'
import { erroresPorCampo } from '../../utilidades/campos'
import { fechaDeHoy } from '../../utilidades/fechas'
import { RONDAS } from '../../utilidades/juego'
import { validarClases } from '../../validadores/horario'
import {
  type DatosDeCarrera,
  validarCarrera,
  validarElecciones,
  validarHabilidades,
  validarSector,
} from '../../validadores/perfil'
import { JuegoDeGustos } from './JuegoDeGustos'

type Clase = components['schemas']['Clase']
type EstudianteEditable = components['schemas']['EstudianteEditable']
type Gusto = components['schemas']['Gusto']

const PASOS = [
  { titulo: 'Tu carrera', descripcion: 'Cuéntanos qué estudias en la Central.' },
  { titulo: 'Tus habilidades', descripcion: 'Elige entre 2 y 15 cosas que sabes hacer.' },
  { titulo: 'Tu horario de clases', descripcion: 'Así solo te avisamos de trabajos que caben en tu semana.' },
  { titulo: '¿Qué prefieres hacer?', descripcion: 'Elige una opción en cada una de las 6 rondas.' },
  { titulo: '¿Dónde vives?', descripcion: 'Es opcional y privado: te ayuda a ver trabajos cercanos.' },
] as const

/** Devuelve el primer paso que tiene un error de campo para llevar al estudiante directo allí. */
export function pasoDeError(errores: Record<string, string>): number | null {
  if (errores.carrera || errores.semestre || errores.fechaNacimiento) return 0
  if (errores.habilidades) return 1
  if (errores.clases) return 2
  if (errores.elecciones) return 3
  if (errores.sector) return 4
  return null
}

async function salir() {
  try {
    await pedir('delete', '/sesiones/actual')
  } catch {
    // Aunque no haya conexión, el estudiante debe poder salir de este dispositivo.
  }
  guardarSesion(null)
}

export function CrearPerfil({ sesion }: { sesion: Sesion }) {
  const { carga, reintentar } = useCatalogos()
  const [paso, setPaso] = useState(0)
  const [carrera, setCarrera] = useState<DatosDeCarrera>({
    carrera: '',
    semestre: null,
    fechaNacimiento: '',
  })
  const [habilidades, setHabilidades] = useState<string[]>([])
  const [clases, setClases] = useState<Clase[]>([])
  const [elecciones, setElecciones] = useState<(Gusto | null)[]>(() => RONDAS.map(() => null))
  const [sector, setSector] = useState<string | null>(null)
  const [errores, setErrores] = useState<Record<string, string>>({})
  const [errorGeneral, setErrorGeneral] = useState('')
  const [guardando, setGuardando] = useState(false)

  const cabecera = (
    <header className="avance-perfil">
      <div className="avance-marca">
        <img src="/logo.png" alt="" width="34" height="34" />
        <span>camello</span>
      </div>
      <div className="avance-derecha">
        <ol className="arcos-pasos" aria-label={`Paso ${paso + 1} de ${PASOS.length}`}>
          {PASOS.map((uno, indice) => (
            <li
              key={uno.titulo}
              className={`arco-paso ${indice === paso ? 'actual' : ''}`}
              aria-current={indice === paso ? 'step' : undefined}
            >
              <span className="solo-lector">
                Paso {indice + 1}: {uno.titulo}
              </span>
            </li>
          ))}
        </ol>
        <Boton variante="borde" chico onClick={salir}>
          Salir
        </Boton>
      </div>
    </header>
  )

  if (carga.estado === 'cargando') {
    return (
      <div className="pagina-perfil">
        {cabecera}
        <main className="perfil-contenido">
          <Tarjeta>
            <p role="status">Cargando opciones para crear tu perfil…</p>
          </Tarjeta>
        </main>
      </div>
    )
  }

  if (carga.estado === 'error') {
    return (
      <div className="pagina-perfil">
        {cabecera}
        <main className="perfil-contenido">
          <Tarjeta className="estado-bloque">
            <p role="alert">{carga.mensaje}</p>
            <Boton onClick={reintentar}>Reintentar</Boton>
          </Tarjeta>
        </main>
      </div>
    )
  }

  const { catalogos } = carga
  const nombresDeCarreras = catalogos.carreras.map((una) => una.nombre)
  const nombresDeBarrios = catalogos.barrios.map((uno) => uno.nombre)

  if (nombresDeCarreras.length === 0) {
    return (
      <div className="pagina-perfil">
        {cabecera}
        <main className="perfil-contenido">
          <Tarjeta className="estado-bloque">
            <p role="status">Todavía no hay carreras disponibles para continuar.</p>
            <Boton onClick={reintentar}>Reintentar</Boton>
          </Tarjeta>
        </main>
      </div>
    )
  }

  const carreraElegida = catalogos.carreras.find((una) => una.nombre === carrera.carrera)
  const sugerencias = carreraElegida?.habilidades ?? []
  const hoy = fechaDeHoy()

  function validarPaso(indice: number): Record<string, string> {
    if (indice === 0) return validarCarrera(carrera, nombresDeCarreras, hoy)
    if (indice === 1) {
      const problema = validarHabilidades(habilidades)
      return problema ? { habilidades: problema } : {}
    }
    if (indice === 2) {
      const problema = validarClases(clases)
      return problema ? { clases: problema } : {}
    }
    if (indice === 3) {
      const problema = validarElecciones(elecciones)
      return problema ? { elecciones: problema } : {}
    }
    const problema = validarSector(sector, nombresDeBarrios)
    return problema ? { sector: problema } : {}
  }

  function avanzar() {
    setErrorGeneral('')
    const problemas = validarPaso(paso)
    if (Object.keys(problemas).length > 0) {
      setErrores(problemas)
      return
    }
    setErrores({})
    setPaso((actual) => Math.min(actual + 1, PASOS.length - 1))
  }

  function retroceder() {
    setErrores({})
    setErrorGeneral('')
    setPaso((actual) => Math.max(actual - 1, 0))
  }

  async function guardar() {
    setErrorGeneral('')
    const todos: Record<string, string> = {
      ...validarPaso(0),
      ...validarPaso(1),
      ...validarPaso(2),
      ...validarPaso(3),
      ...validarPaso(4),
    }
    const primerPasoConError = pasoDeError(todos)
    if (primerPasoConError !== null) {
      setErrores(todos)
      setPaso(primerPasoConError)
      return
    }

    setErrores({})
    setGuardando(true)
    const cuerpo: EstudianteEditable = {
      carrera: carrera.carrera,
      semestre: carrera.semestre!,
      fechaNacimiento: carrera.fechaNacimiento,
      habilidades,
      sector,
      clases,
      elecciones: elecciones as Gusto[],
    }
    try {
      await pedir('put', '/estudiantes/yo', { cuerpo })
      marcarPerfilCompleto()
    } catch (causa) {
      if (causa instanceof ErrorDeApi) {
        if (causa.codigo === 'DATOS_INVALIDOS') {
          const marcados = erroresPorCampo(causa.campos)
          setErrores(marcados)
          const destino = pasoDeError(marcados)
          if (destino !== null) setPaso(destino)
          if (Object.keys(marcados).length === 0) setErrorGeneral(causa.message)
        } else if (causa.codigo === 'SIN_SESION') {
          guardarSesion(null)
        } else {
          setErrorGeneral(causa.message)
        }
      } else {
        setErrorGeneral('No pudimos guardar tu perfil. Inténtalo otra vez.')
      }
    } finally {
      setGuardando(false)
    }
  }

  const actual = PASOS[paso]

  return (
    <div className="pagina-perfil">
      {cabecera}
      <main className="perfil-contenido">
        <div className="perfil-encabezado">
          <p className="ayuda">
            Hola, {sesion.cuenta.nombre}. Paso {paso + 1} de {PASOS.length}
          </p>
          <h1>{actual.titulo}</h1>
          <p className="ayuda">{actual.descripcion}</p>
        </div>

        <Tarjeta>
          {paso === 0 && (
            <CamposDeCarrera
              valor={carrera}
              onChange={(valor) => {
                setCarrera(valor)
                setErrores({})
              }}
              carreras={nombresDeCarreras}
              errores={errores}
              hoy={hoy}
            />
          )}

          {paso === 1 && (
            <CamposDeHabilidades
              valor={habilidades}
              onChange={(valor) => {
                setHabilidades(valor)
                setErrores({})
              }}
              sugerencias={sugerencias}
              error={errores.habilidades}
            />
          )}

          {paso === 2 && (
            <CamposDeHorario
              valor={clases}
              onChange={(valor) => {
                setClases(valor)
                setErrores({})
              }}
              error={errores.clases}
            />
          )}

          {paso === 3 && (
            <JuegoDeGustos
              valor={elecciones}
              onChange={(valor) => {
                setElecciones(valor)
                setErrores({})
              }}
              error={errores.elecciones}
            />
          )}

          {paso === 4 && (
            <CampoDeSector
              valor={sector}
              onChange={(valor) => {
                setSector(valor)
                setErrores({})
              }}
              barrios={nombresDeBarrios}
              error={errores.sector}
            />
          )}

          {errorGeneral && (
            <p className="aviso-error" role="alert">
              {errorGeneral}
            </p>
          )}

          <div className="acciones-paso">
            {paso > 0 ? (
              <Boton variante="borde" onClick={retroceder} disabled={guardando}>
                Atrás
              </Boton>
            ) : (
              <span />
            )}
            {paso < PASOS.length - 1 ? (
              <Boton onClick={avanzar}>Siguiente</Boton>
            ) : (
              <Boton onClick={guardar} disabled={guardando}>
                {guardando ? 'Guardando perfil…' : 'Guardar perfil'}
              </Boton>
            )}
          </div>
        </Tarjeta>
      </main>
    </div>
  )
}
