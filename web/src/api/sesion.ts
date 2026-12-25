import { arquitecturaActual } from './arquitecturas'
import type { components } from './tipos'

export type Sesion = components['schemas']['Sesion']

// Cada arquitectura tiene su sesión: el token de una puede no servir en otra.
const clave = () => `camello.sesion.${arquitecturaActual().codigo}`

const oyentes = new Set<() => void>()

export const textoDeSesion = () => localStorage.getItem(clave())

export function leerSesion(): Sesion | null {
  const texto = textoDeSesion()
  return texto ? JSON.parse(texto) : null
}

export function guardarSesion(sesion: Sesion | null) {
  if (sesion) localStorage.setItem(clave(), JSON.stringify(sesion))
  else localStorage.removeItem(clave())
  oyentes.forEach((avisar) => avisar())
}

/** Parte de la sesión guardada: `pedir` pudo renovar el token, y el anterior ya no sirve. */
export function marcarPerfilCompleto() {
  const sesion = leerSesion()
  if (sesion) guardarSesion({ ...sesion, perfilCompleto: true })
}

/** Avisa los cambios de esta pestaña y también los de otras. */
export function suscribirSesion(avisar: () => void) {
  oyentes.add(avisar)
  window.addEventListener('storage', avisar)
  return () => {
    oyentes.delete(avisar)
    window.removeEventListener('storage', avisar)
  }
}
