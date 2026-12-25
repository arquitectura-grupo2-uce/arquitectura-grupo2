import { useState } from 'react'
import { arquitecturaActual } from '../../api/arquitecturas'
import type { components } from '../../api/tipos'
import { Boton } from '../../componentes/Boton'
import { Tarjeta } from '../../componentes/Tarjeta'
import { Ingreso } from './Ingreso'
import { Registro } from './Registro'
import { VerificacionDeCodigo } from './VerificacionDeCodigo'

type Rol = components['schemas']['Rol']

type Pantalla =
  | { vista: 'inicio' }
  | { vista: 'ingresar'; correo?: string }
  | { vista: 'registrar'; rol: Rol }
  | { vista: 'codigo'; correo: string; origen: 'registro' | 'ingreso' }

export function Cuentas() {
  const [pantalla, setPantalla] = useState<Pantalla>({ vista: 'inicio' })
  const conEjemplos = arquitecturaActual().url === null

  return (
    <main className="entrada">
      <div className="entrada-marca">
        <img src="/logo.png" alt="" width="96" height="96" />
        <h1>Camello</h1>
        <p className="ayuda">Trabajo estudiantil en Quito</p>
      </div>

      {pantalla.vista === 'inicio' && (
        <Tarjeta>
          <p className="entrada-pregunta">¿Cómo quieres usar Camello?</p>
          <Boton onClick={() => setPantalla({ vista: 'registrar', rol: 'ESTUDIANTE' })}>
            Busco camello
          </Boton>
          <Boton
            variante="borde"
            onClick={() => setPantalla({ vista: 'registrar', rol: 'EMPLEADOR' })}
          >
            Ofrezco camello
          </Boton>
          <div className="entrada-separador">
            <button
              type="button"
              className="enlace-texto"
              onClick={() => setPantalla({ vista: 'ingresar' })}
            >
              Ya tengo cuenta, quiero ingresar
            </button>
          </div>
          {conEjemplos && (
            <p className="ayuda">
              Modo de ejemplo: puedes ingresar con dani@uce.edu.ec o crear una cuenta nueva. Cualquier
              código sirve, menos 0000.
            </p>
          )}
        </Tarjeta>
      )}

      {pantalla.vista === 'ingresar' && (
        <Ingreso
          correoInicial={pantalla.correo}
          alEnviarCodigo={(correo) => setPantalla({ vista: 'codigo', correo, origen: 'ingreso' })}
          alVolver={() => setPantalla({ vista: 'inicio' })}
        />
      )}

      {pantalla.vista === 'registrar' && (
        <Registro
          rol={pantalla.rol}
          alCambiarRol={(rol) => setPantalla({ vista: 'registrar', rol })}
          alRegistrar={(correo) => setPantalla({ vista: 'codigo', correo, origen: 'registro' })}
          alIrAIngreso={(correo) => setPantalla({ vista: 'ingresar', correo })}
          alVolver={() => setPantalla({ vista: 'inicio' })}
        />
      )}

      {pantalla.vista === 'codigo' && (
        <VerificacionDeCodigo
          correo={pantalla.correo}
          origen={pantalla.origen}
          alVolver={() =>
            setPantalla(
              pantalla.origen === 'registro'
                ? { vista: 'inicio' }
                : { vista: 'ingresar', correo: pantalla.correo },
            )
          }
        />
      )}
    </main>
  )
}
