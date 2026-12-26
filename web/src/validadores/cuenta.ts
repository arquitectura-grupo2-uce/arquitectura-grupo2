import type { components } from '../api/tipos'

type Rol = components['schemas']['Rol']

const FORMATO_DE_CORREO = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
const TIPOS_DE_FOTO = ['image/jpeg', 'image/png']
export const MAXIMO_DE_FOTO = 5 * 1024 * 1024

/** Un estudiante solo entra con el correo de la Central. */
export function validarCorreo(correo: string, rol?: Rol): string | null {
  const limpio = correo.trim()
  if (!limpio) return 'Escribe tu correo.'
  if (limpio.length > 120 || !FORMATO_DE_CORREO.test(limpio)) return 'Revisa tu correo.'
  if (rol === 'ESTUDIANTE' && !limpio.toLowerCase().endsWith('@uce.edu.ec')) {
    return 'Usa tu correo @uce.edu.ec'
  }
  return null
}

export function validarNombre(nombre: string): string | null {
  const largo = nombre.trim().length
  if (largo < 2) return 'Escribe tu nombre y apellido.'
  if (largo > 80) return 'El nombre admite hasta 80 letras.'
  return null
}

/** El contrato exige foto: JPG o PNG de hasta 5 MB. */
export function validarFoto(foto: Pick<File, 'type' | 'size'> | null): string | null {
  if (!foto) return 'Sube una foto tuya.'
  if (!TIPOS_DE_FOTO.includes(foto.type)) return 'La foto debe ser JPG o PNG.'
  if (foto.size > MAXIMO_DE_FOTO) return 'La foto pesa más de 5 MB.'
  return null
}

export function validarCodigo(codigo: string): string | null {
  return /^\d{4}$/.test(codigo) ? null : 'Escribe los 4 números del código.'
}

export interface DatosDeRegistro {
  rol: Rol
  nombre: string
  correo: string
  aceptaTerminos: boolean
  foto: Pick<File, 'type' | 'size'> | null
}

type ErroresDeRegistro = Partial<Record<'nombre' | 'correo' | 'foto' | 'aceptaTerminos', string>>

export function validarRegistro(datos: DatosDeRegistro): ErroresDeRegistro {
  const errores: ErroresDeRegistro = {
    nombre: validarNombre(datos.nombre) ?? undefined,
    correo: validarCorreo(datos.correo, datos.rol) ?? undefined,
    foto: validarFoto(datos.foto) ?? undefined,
    aceptaTerminos: datos.aceptaTerminos ? undefined : 'Acepta los términos para continuar.',
  }
  return Object.fromEntries(Object.entries(errores).filter(([, mensaje]) => mensaje))
}
