import { useCallback, useEffect, useState } from 'react'
import { pedir } from '../api/cliente'
import { ErrorDeApi } from '../api/errores'
import type { components } from '../api/tipos'

type Catalogos = components['schemas']['Catalogos']

type Carga =
  | { estado: 'cargando' }
  | { estado: 'error'; mensaje: string }
  | { estado: 'listo'; catalogos: Catalogos }

/** Carga GET /catalogos con su espera, su error y la opción de reintentar. */
export function useCatalogos() {
  const [carga, setCarga] = useState<Carga>({ estado: 'cargando' })
  const [intento, setIntento] = useState(0)

  useEffect(() => {
    let vigente = true
    setCarga({ estado: 'cargando' })
    pedir('get', '/catalogos').then(
      (catalogos) => vigente && setCarga({ estado: 'listo', catalogos }),
      (error) => {
        const mensaje = error instanceof ErrorDeApi ? error.message : 'No pudimos cargar las listas.'
        if (vigente) setCarga({ estado: 'error', mensaje })
      },
    )
    // Si la página se cierra antes de la respuesta, no se actualiza nada.
    return () => {
      vigente = false
    }
  }, [intento])

  const reintentar = useCallback(() => setIntento((numero) => numero + 1), [])
  return { carga, reintentar }
}
