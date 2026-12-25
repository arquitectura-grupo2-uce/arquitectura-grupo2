import { ErrorDeApi } from '../api/errores'
import type { components } from '../api/tipos'

type Esquemas = components['schemas']
type Oferta = Esquemas['Oferta']
type Turno = Esquemas['Turno']
type Nota = Esquemas['Nota']
type Dia = Esquemas['Dia']
type Categoria = Esquemas['Categoria']
type Estilo = Esquemas['Estilo']
type Promesa = Esquemas['Promesa']
type EstadoDeRevision = Esquemas['EstadoDeRevision']

const DIAS: Record<Dia, string> = {
  LUNES: 'lunes',
  MARTES: 'martes',
  MIERCOLES: 'miércoles',
  JUEVES: 'jueves',
  VIERNES: 'viernes',
  SABADO: 'sábado',
  DOMINGO: 'domingo',
}

export const MESES = [
  'enero',
  'febrero',
  'marzo',
  'abril',
  'mayo',
  'junio',
  'julio',
  'agosto',
  'septiembre',
  'octubre',
  'noviembre',
  'diciembre',
]

const capitalizar = (texto: string) => texto.charAt(0).toUpperCase() + texto.slice(1)

/** «Miércoles, 14:00 a 17:00» o, si es de un solo día, «Sábado, 16 de enero de 2027, 09:00 a 13:00». */
export function formatearTurno(turno: Turno): string {
  const horas = `${turno.desde} a ${turno.hasta}`
  if (turno.tipo === 'SEMANAL') return `${capitalizar(DIAS[turno.dia])}, ${horas}`
  const [anio, mes, dia] = turno.fecha.split('-').map(Number)
  // En UTC no se corre al día anterior por la zona horaria.
  const semana = ['domingo', 'lunes', 'martes', 'miércoles', 'jueves', 'viernes', 'sábado'][
    new Date(Date.UTC(anio, mes - 1, dia)).getUTCDay()
  ]
  return `${capitalizar(semana)}, ${dia} de ${MESES[mes - 1]} de ${anio}, ${horas}`
}

/** Etiqueta corta del turno para las filas del inicio: «cada mar» o «16 ene». */
export function etiquetaDiaCorta(turno: Turno): string {
  if (turno.tipo === 'SEMANAL') {
    const cortos: Record<Dia, string> = {
      LUNES: 'lun',
      MARTES: 'mar',
      MIERCOLES: 'mié',
      JUEVES: 'jue',
      VIERNES: 'vie',
      SABADO: 'sáb',
      DOMINGO: 'dom',
    }
    return `cada ${cortos[turno.dia]}`
  }
  const [, mes, dia] = turno.fecha.split('-').map(Number)
  return `${dia} ${MESES[mes - 1].slice(0, 3)}`
}

export function formatearDinero(monto: number): string {
  if (Number.isInteger(monto)) return `$${monto}`
  return `$${monto.toFixed(2).replace('.', ',').replace(/0$/, '')}`
}

/** Semanal: «$72 al mes». De un solo día: «$25 por un día». */
export function formatearPago(oferta: Pick<Oferta, 'pagoPorDia' | 'pagoMensualEstimado'>): string {
  return oferta.pagoMensualEstimado !== null
    ? `${formatearDinero(oferta.pagoMensualEstimado)} al mes`
    : `${formatearDinero(oferta.pagoPorDia)} por un día`
}

export function formatearKm(km: number): string {
  return `${String(km).replace('.', ',')} km`
}

/** Promedio con coma decimal: «4,5 de 5». Sin notas visibles: «Sin notas todavía». */
export function formatearNota(nota: Pick<Nota, 'promedio'>): string {
  return nota.promedio === null ? 'Sin notas todavía' : `${String(nota.promedio).replace('.', ',')} de 5`
}

/** Ruta en Google Maps solo con el barrio y la ciudad; sin punto de partida. */
export function enlaceAMaps(barrio: string, modo?: 'walking' | 'bicycling' | 'transit'): string {
  const base = `https://www.google.com/maps/dir/?api=1&destination=${encodeURIComponent(`${barrio}, Quito`)}`
  return modo ? `${base}&travelmode=${modo}` : base
}

const CATEGORIAS: Record<Categoria, string> = {
  SOPORTE_TECNICO: 'Soporte técnico',
  PAGINAS_WEB: 'Páginas web',
  ENSENANZA: 'Enseñanza',
  DATOS: 'Datos',
  FOTO_Y_REDES: 'Foto y redes',
  BIBLIOTECA: 'Biblioteca',
  INVENTARIO: 'Inventario',
  AUDIO: 'Audio',
  ATENCION_AL_PUBLICO: 'Atención al público',
}

export const nombreDeCategoria = (categoria: Categoria) => CATEGORIAS[categoria]

const ESTILOS: Record<Estilo, string> = {
  EXPLICA_AL_INICIO: 'Explica todo al inicio',
  DEJA_DESCUBRIR: 'Deja descubrir',
  CON_MOVIMIENTO: 'Con movimiento',
  TRANQUILO: 'Tranquilo',
  BUSCA_EXPERIENCIA: 'Busca experiencia',
  ENSENA_DESDE_CERO: 'Enseña desde cero',
  HORARIO_CONVERSABLE: 'Horario conversable',
  HORARIO_FIJO: 'Horario fijo',
  EN_EQUIPO: 'En equipo',
  A_TU_RITMO: 'A tu ritmo',
}

export const nombreDeEstilo = (estilo: Estilo) => ESTILOS[estilo]

const PROMESAS: Record<Promesa, string> = {
  FALTAR_EN_EXAMENES: 'Puede faltar en semana de exámenes',
  DA_ALMUERZO: 'Da almuerzo',
  PAGA_EL_MISMO_DIA: 'Paga el mismo día',
}

export const nombreDePromesa = (promesa: Promesa) => PROMESAS[promesa]

const REVISIONES: Record<EstadoDeRevision, string> = {
  REVISADA: 'Revisada',
  EN_REVISION: 'En revisión',
  NO_PEDIDA: 'No pedida',
}

export const nombreDeRevision = (estado: EstadoDeRevision) => REVISIONES[estado]

export const nombreDePago = (forma: Oferta['formaDePago']) =>
  forma === 'TRANSFERENCIA' ? 'Transferencia' : 'Efectivo'

/** «5 de octubre de 2026» desde una fecha `AAAA-MM-DD`, sin correrse de día por la zona horaria. */
export function formatearFecha(fecha: string): string {
  const [anio, mes, dia] = fecha.split('-').map(Number)
  return `${dia} de ${MESES[mes - 1]} de ${anio}`
}

/** El mensaje se elige por el `codigo` del error, nunca por su texto. */
export function textoDeError(error: unknown): string {
  if (error instanceof ErrorDeApi) {
    if (error.codigo === 'PERFIL_INCOMPLETO') return 'Completa tu perfil para ver los trabajos que van contigo.'
    if (error.codigo === 'NO_EXISTE') return 'No encontramos lo que buscas. Puede que ya no esté disponible.'
    if (error.codigo === 'SIN_SESION') return 'Tu sesión venció. Inicia sesión otra vez.'
    if (error.codigo === 'SIN_CONEXION') return 'No pudimos conectarnos. Revisa tu conexión e inténtalo otra vez.'
    return error.message
  }
  return 'Pasó algo inesperado. Inténtalo otra vez.'
}
