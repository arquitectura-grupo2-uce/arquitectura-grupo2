import type { ErrorDeApi } from '../api/errores'

/**
 * Agrupa los `campos` de DATOS_INVALIDOS por el campo del formulario:
 * `clases[2].hasta` se muestra en `clases`. Si hay varios, queda el primero.
 */
export function erroresPorCampo(campos: ErrorDeApi['campos']): Record<string, string> {
  const errores: Record<string, string> = {}
  for (const { campo, mensaje } of campos) {
    const raiz = campo.split(/[.[]/)[0]
    errores[raiz] ??= mensaje
  }
  return errores
}
