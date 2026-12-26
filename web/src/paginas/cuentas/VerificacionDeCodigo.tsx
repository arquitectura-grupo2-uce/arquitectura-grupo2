import { useState, type FormEvent } from 'react'
import { pedir } from '../../api/cliente'
import { ErrorDeApi } from '../../api/errores'
import { guardarSesion } from '../../api/sesion'
import { Boton } from '../../componentes/Boton'
import { Campo } from '../../componentes/Campo'
import { Tarjeta } from '../../componentes/Tarjeta'
import { erroresPorCampo } from '../../utilidades/campos'
import { validarCodigo } from '../../validadores/cuenta'

interface Props {
  correo: string
  origen: 'registro' | 'ingreso'
  alVolver: () => void
}

export function VerificacionDeCodigo({ correo, origen, alVolver }: Props) {
  const [codigo, setCodigo] = useState('')
  const [errorCodigo, setErrorCodigo] = useState('')
  const [errorGeneral, setErrorGeneral] = useState('')
  const [codigoInvalido, setCodigoInvalido] = useState(false)
  const [avisoReenvio, setAvisoReenvio] = useState('')
  const [enviando, setEnviando] = useState(false)
  const [reenviando, setReenviando] = useState(false)

  async function entrar(evento: FormEvent) {
    evento.preventDefault()
    const limpio = codigo.trim()
    const problema = validarCodigo(limpio)
    if (problema) {
      setErrorCodigo(problema)
      setErrorGeneral('')
      setCodigoInvalido(false)
      return
    }
    setErrorCodigo('')
    setErrorGeneral('')
    setCodigoInvalido(false)
    setAvisoReenvio('')
    setEnviando(true)
    try {
      const sesion = await pedir('post', '/sesiones', { cuerpo: { correo, codigo: limpio } })
      guardarSesion(sesion)
    } catch (causa) {
      if (causa instanceof ErrorDeApi) {
        if (causa.codigo === 'CODIGO_INVALIDO') {
          setCodigoInvalido(true)
          setErrorGeneral(causa.message)
        } else if (causa.codigo === 'DATOS_INVALIDOS') {
          const campos = erroresPorCampo(causa.campos)
          setErrorCodigo(campos.codigo ?? '')
          setErrorGeneral(campos.codigo ? '' : campos.correo ?? causa.message)
        } else {
          setErrorGeneral(causa.message)
        }
      } else {
        setErrorGeneral('No pudimos verificar el código. Inténtalo otra vez.')
      }
    } finally {
      setEnviando(false)
    }
  }

  async function pedirOtroCodigo() {
    setReenviando(true)
    setAvisoReenvio('')
    setErrorGeneral('')
    setCodigoInvalido(false)
    try {
      await pedir('post', '/codigos', { cuerpo: { correo } })
      setCodigo('')
      setAvisoReenvio('Enviamos un código nuevo a tu correo.')
    } catch (causa) {
      setErrorGeneral(
        causa instanceof ErrorDeApi ? causa.message : 'No pudimos enviar otro código.',
      )
    } finally {
      setReenviando(false)
    }
  }

  return (
    <Tarjeta>
      <h2 className="cuenta-titulo">
        {origen === 'registro' ? 'Verifica tu correo' : 'Escribe tu código'}
      </h2>
      <p className="ayuda">
        {origen === 'registro'
          ? `Enviamos un código de 4 números a ${correo} para confirmar tu cuenta.`
          : `Si existe una cuenta con ${correo}, enviamos un código de 4 números.`}
      </p>

      <form className="formulario-cuenta" onSubmit={entrar} noValidate>
        <Campo
          etiqueta="Código de 4 números"
          inputMode="numeric"
          autoComplete="one-time-code"
          maxLength={4}
          placeholder="0000"
          value={codigo}
          onChange={(evento) => {
            setCodigo(evento.target.value.replace(/\D/g, '').slice(0, 4))
            if (errorCodigo) setErrorCodigo('')
          }}
          error={errorCodigo || undefined}
        />

        {avisoReenvio && (
          <p className="aviso-info" role="status">
            {avisoReenvio}
          </p>
        )}

        {errorGeneral && (
          <div className="aviso-error" role="alert">
            <p>{errorGeneral}</p>
            {codigoInvalido && (
              <Boton variante="borde" chico onClick={pedirOtroCodigo} disabled={reenviando}>
                {reenviando ? 'Enviando…' : 'Pedir otro código'}
              </Boton>
            )}
          </div>
        )}

        <div className="acciones-cuenta">
          <Boton type="submit" disabled={enviando}>
            {enviando
              ? 'Verificando…'
              : origen === 'registro'
                ? 'Verificar y entrar'
                : 'Entrar'}
          </Boton>
          {!codigoInvalido && (
            <Boton variante="borde" onClick={pedirOtroCodigo} disabled={reenviando || enviando}>
              {reenviando ? 'Enviando…' : 'Pedir otro código'}
            </Boton>
          )}
          <Boton variante="claro" chico onClick={alVolver} disabled={enviando}>
            Usar otro correo
          </Boton>
        </div>
      </form>
    </Tarjeta>
  )
}
