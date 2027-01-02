import type { ChangeEvent } from 'react'
import { arquitecturaActual, elegirArquitectura, listarArquitecturas } from '../api/arquitecturas'

/** La web es la misma para todas: solo cambia el backend que responde. */
export function SelectorDeArquitectura() {
  function cambiar(evento: ChangeEvent<HTMLSelectElement>) {
    elegirArquitectura(evento.target.value)
    // Al recargar, la sesión y los catálogos se piden a la arquitectura nueva.
    window.location.reload()
  }

  return (
    <label className="selector-arquitectura">
      Arquitectura
      <select defaultValue={arquitecturaActual().codigo} onChange={cambiar}>
        {listarArquitecturas().map(({ codigo, nombre }) => (
          <option key={codigo} value={codigo}>
            {nombre}
          </option>
        ))}
      </select>
    </label>
  )
}
