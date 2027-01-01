import { useState } from 'react'
import { arquitecturaActual } from '../../api/arquitecturas'
import type { components } from '../../api/tipos'
import { SelectorDeArquitectura } from '../../componentes/SelectorDeArquitectura'
import { Ingreso } from './Ingreso'
import { Registro } from './Registro'
import { VerificacionDeCodigo } from './VerificacionDeCodigo'

type Rol = components['schemas']['Rol']

type Pantalla =
  | { vista: 'inicio' }
  | { vista: 'ingresar'; rol: Rol; correo?: string }
  | { vista: 'registrar'; rol: Rol }
  | { vista: 'codigo'; rol: Rol; correo: string; origen: 'registro' | 'ingreso' }

export function Cuentas() {
  const [pantalla, setPantalla] = useState<Pantalla>({ vista: 'inicio' })
  const conEjemplos = arquitecturaActual().url === null

  return (
    <main
      className={
        pantalla.vista === 'registrar' ? 'entrada entrada-registro' : 'entrada entrada-menta'
      }
    >
      {pantalla.vista === 'inicio' && (
        <section className="entrada-inicio" aria-labelledby="entrada-titulo">
          <div className="entrada-cabecera">
            <div className="camello-marca camello-marca-centro">
              <img src="/logo.png" alt="" width="50" height="50" />
              <span>camello</span>
            </div>
            <h1 id="entrada-titulo">¿Quién eres hoy?</h1>
            <p className="entrada-primera-vez">
              ¿Es tu primera vez?{' '}
              <button
                type="button"
                className="enlace-texto"
                onClick={() => setPantalla({ vista: 'registrar', rol: 'ESTUDIANTE' })}
              >
                Crear cuenta
              </button>
            </p>
            {conEjemplos && (
              <p className="ayuda entrada-ejemplo">
                Modo de ejemplo: puedes entrar con dani@uce.edu.ec o crear una cuenta (cualquier
                código menos 0000).
              </p>
            )}
            <SelectorDeArquitectura />
          </div>

          <div className="entrada-arcos">
            <button
              type="button"
              className="arco-eleccion arco-estudiante"
              onClick={() => setPantalla({ vista: 'ingresar', rol: 'ESTUDIANTE' })}
            >
              <span className="arco-eleccion-texto">
                <strong>Estudiante</strong>
                <span>Quiero un camello</span>
              </span>
              <img
                src="/dibujos/persona-estudiante.svg"
                alt=""
                className="arco-eleccion-dibujo"
              />
            </button>

            <button
              type="button"
              className="arco-eleccion arco-empleador"
              onClick={() => setPantalla({ vista: 'ingresar', rol: 'EMPLEADOR' })}
            >
              <span className="arco-eleccion-texto">
                <strong>Empleador</strong>
                <span>Necesito a alguien</span>
              </span>
              <img
                src="/dibujos/persona-empleador.svg"
                alt=""
                className="arco-eleccion-dibujo"
              />
            </button>
          </div>
        </section>
      )}

      {pantalla.vista === 'ingresar' && (
        <Ingreso
          rol={pantalla.rol}
          correoInicial={pantalla.correo}
          alEnviarCodigo={(correo) =>
            setPantalla({ vista: 'codigo', rol: pantalla.rol, correo, origen: 'ingreso' })
          }
          alIrARegistro={() => setPantalla({ vista: 'registrar', rol: pantalla.rol })}
          alVolver={() => setPantalla({ vista: 'inicio' })}
        />
      )}

      {pantalla.vista === 'registrar' && (
        <Registro
          rol={pantalla.rol}
          alCambiarRol={(rol) => setPantalla({ vista: 'registrar', rol })}
          alRegistrar={(correo) =>
            setPantalla({ vista: 'codigo', rol: pantalla.rol, correo, origen: 'registro' })
          }
          alIrAIngreso={(correo) =>
            setPantalla({ vista: 'ingresar', rol: pantalla.rol, correo })
          }
        />
      )}

      {pantalla.vista === 'codigo' && (
        <VerificacionDeCodigo
          correo={pantalla.correo}
          origen={pantalla.origen}
          alVolver={() =>
            setPantalla(
              pantalla.origen === 'registro'
                ? { vista: 'registrar', rol: pantalla.rol }
                : { vista: 'ingresar', rol: pantalla.rol, correo: pantalla.correo },
            )
          }
        />
      )}
    </main>
  )
}
