import { useState, type FormEvent } from 'react'
import { pedir } from '../../api/cliente'
import { ErrorDeApi } from '../../api/errores'
import { Boton } from '../../componentes/Boton'
import { Campo } from '../../componentes/Campo'
import { Tarjeta } from '../../componentes/Tarjeta'
import { erroresPorCampo } from '../../utilidades/campos'
import { validarCorreo } from '../../validadores/cuenta'

interface Props {
  correoInicial?: string
  alEnviarCodigo: (correo: string) => void
  alVolver: () => void
}

export function Ingreso({ correoInicial = '', alEnviarCodigo, alVolver }: Props) {
  const [correo, setCorreo] = useState(correoInicial)
  const [errorCorreo, setErrorCorreo] = useState('')
  const [errorGeneral, setErrorGeneral] = useState('')
  const [enviando, setEnviando] = useState(false)

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    const limpio = correo.trim()
    const problema = validarCorreo(limpio)
    if (problema) {
      setErrorCorreo(problema)
      setErrorGeneral('')
      return
    }
    setErrorCorreo('')
    setErrorGeneral('')
    setEnviando(true)
    try {
      await pedir('post', '/codigos', { cuerpo: { correo: limpio } })
      alEnviarCodigo(limpio)
    } catch (causa) {
      if (causa instanceof ErrorDeApi) {
        if (causa.codigo === 'DATOS_INVALIDOS') {
          const campos = erroresPorCampo(causa.campos)
          setErrorCorreo(campos.correo ?? '')
          setErrorGeneral(campos.correo ? '' : causa.message)
        } else {
          setErrorGeneral(causa.message)
        }
      } else {
        setErrorGeneral('No pudimos enviar el código. Inténtalo otra vez.')
      }
    } finally {
      setEnviando(false)
    }
  }

  return (
    <Tarjeta>
      <h2 className="cuenta-titulo">Ingresar</h2>
      <p className="ayuda">Escribe tu correo y te enviaremos un código de 4 números.</p>
      <form className="formulario-cuenta" onSubmit={enviar} noValidate>
        <Campo
          etiqueta="Correo"
          type="email"
          autoComplete="email"
          maxLength={120}
          value={correo}
          onChange={(evento) => {
            setCorreo(evento.target.value)
            if (errorCorreo) setErrorCorreo('')
          }}
          error={errorCorreo || undefined}
        />
        {errorGeneral && (
          <p className="aviso-error" role="alert">
            {errorGeneral}
          </p>
        )}
        <div className="acciones-cuenta">
          <Boton type="submit" disabled={enviando}>
            {enviando ? 'Enviando código…' : 'Enviar código'}
          </Boton>
          <Boton variante="borde" onClick={alVolver} disabled={enviando}>
            Volver
          </Boton>
        </div>
      </form>
    </Tarjeta>
  )
}
