import type { ReactNode } from 'react'
import { Boton } from '../../componentes/Boton'

export function Cargando({ texto }: { texto: string }) {
  return <p aria-live="polite">{texto}</p>
}

export function ErrorConReintentar({ mensaje, alReintentar }: { mensaje: string; alReintentar?: () => void }) {
  return (
    <div className="error-caja" role="alert">
      <p>{mensaje}</p>
      {alReintentar && (
        <Boton variante="borde" chico onClick={alReintentar}>
          Reintentar
        </Boton>
      )}
    </div>
  )
}

export function Vacio({ children }: { children: ReactNode }) {
  return <p>{children}</p>
}
