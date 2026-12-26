import { renderToStaticMarkup } from 'react-dom/server'
import { MemoryRouter } from 'react-router'
import { expect, test } from 'vitest'
import type { components } from '../../api/tipos'
import { MapaDelBarrio, VistaDeDetalle } from './DetalleDeTrabajo'
import { ErrorConReintentar } from './estados'
import { TareasActuales, VistaRapida } from './Inicio'
import { VistaDeNegocio } from './PerfilDeNegocio'
import { TarjetaDeTrabajo } from './TarjetaDeTrabajo'
import { ListaDeTrabajos } from './Trabajos'

type Esquemas = components['schemas']
type Recomendacion = Esquemas['Recomendacion']

const oferta: Esquemas['Oferta'] = {
  id: 2,
  estado: 'PUBLICADA',
  titulo: 'Página web para una cafetería',
  descripcion: 'Una página sencilla con el menú y la ubicación.',
  categoria: 'PAGINAS_WEB',
  habilidades: ['Páginas web'],
  turno: { tipo: 'UNICO', fecha: '2027-01-16', desde: '09:00', hasta: '13:00' },
  pagoPorDia: 25,
  formaDePago: 'EFECTIVO',
  negocioId: 2,
  nombreNegocio: 'Cafetería La Gasca',
  barrio: 'La Gasca',
  fotoUrl: null,
  pagoMensualEstimado: null,
  publicadaEn: '2026-12-20T09:00:00-05:00',
}

const sinChoque: Recomendacion = {
  oferta: { ...oferta, turno: { tipo: 'SEMANAL', dia: 'MIERCOLES', desde: '14:00', hasta: '17:00' }, pagoMensualEstimado: 72 },
  choque: null,
  afinidad: { total: 81, habilidades: 40, experiencia: 12, cercania: 19, gustos: 10 },
  cercaDeTuCasa: true,
  guardada: false,
}

const conChoque: Recomendacion = {
  ...sinChoque,
  choque: { tipo: 'CLASE', con: 'Programación Web' },
  cercaDeTuCasa: false,
}

const pagina = (elementos: Recomendacion[]): Esquemas['PaginaDeRecomendaciones'] => ({
  pagina: 0,
  tamano: 20,
  total: elementos.length,
  elementos,
})

const negocio: Esquemas['Negocio'] = {
  id: 2,
  nombreNegocio: 'Cafetería La Gasca',
  tipo: 'Cafetería',
  barrio: 'La Gasca',
  buscaAyudaEn: ['Páginas web'],
  estilos: ['EXPLICA_AL_INICIO', 'TRANQUILO', 'ENSENA_DESDE_CERO', 'HORARIO_CONVERSABLE', 'EN_EQUIPO'],
  promesas: ['PAGA_EL_MISMO_DIA'],
  responsable: 'Lucía',
  fotoUrl: '',
  desde: '2026-10-05',
  estudiantesQueTrabajaron: 1,
  seguridad: { correoVerificado: true, identidad: 'REVISADA', direccion: 'EN_REVISION' },
  nota: { promedio: null, cantidad: 0 },
}

const trabajoDe = (estado: Esquemas['EstadoDeTrabajo']): Esquemas['Trabajo'] => ({
  id: 1,
  estado,
  oferta: { ...oferta, turno: { tipo: 'SEMANAL', dia: 'MARTES', desde: '14:00', hasta: '18:00' }, pagoMensualEstimado: 72 },
  estudiante: { id: 1, nombre: 'Dani', fotoUrl: '/logo.png' },
  direccion: 'Calle de ejemplo',
  puedoCalificar: false,
})

const ver = (elemento: React.ReactNode) =>
  renderToStaticMarkup(<MemoryRouter>{elemento}</MemoryRouter>)

test('la tarjeta muestra afinidad, turno, pago y km, sin choque', () => {
  const html = ver(<TarjetaDeTrabajo recomendacion={sinChoque} kmDesdeUce={0.8} />)
  expect(html).toContain('Página web para una cafetería')
  expect(html).toContain('Miércoles, 14:00 a 17:00')
  expect(html).toContain('La Gasca, a 0,8 km')
  expect(html).toContain('$72 al mes')
  expect(html).toContain('Va contigo 81 de 100')
  expect(html).not.toContain('Choca con')
  // Sin foto usa el dibujo de la categoría.
  expect(html).toContain('dibujo-categoria')
})

test('la tarjeta con choque lo dice y atenúa el dibujo', () => {
  const html = ver(<TarjetaDeTrabajo recomendacion={conChoque} kmDesdeUce={0.8} />)
  expect(html).toContain('Choca con Programación Web')
  expect(html).toContain('dibujo-atenuado')
})

test('la lista vacía tiene su mensaje', () => {
  const html = ver(<ListaDeTrabajos pagina={pagina([])} catalogos={null} />)
  expect(html).toContain('No hay trabajos con estos filtros')
})

test('el error se muestra con «Reintentar»', () => {
  const html = ver(<ErrorConReintentar mensaje="Pasó algo inesperado." alReintentar={() => {}} />)
  expect(html).toContain('Pasó algo inesperado.')
  expect(html).toContain('Reintentar')
  expect(html).toContain('role="alert"')
})

test('sin `alReintentar` (NO_EXISTE) no se ofrece reintentar', () => {
  const html = ver(<ErrorConReintentar mensaje="No encontramos lo que buscas." />)
  expect(html).toContain('No encontramos lo que buscas.')
  expect(html).not.toContain('Reintentar')
})

test('el detalle trae las cuatro partes de la afinidad, el pago y el mapa', () => {
  const html = ver(<VistaDeDetalle recomendacion={conChoque} kmDesdeUce={0.8} />)
  expect(html).toContain('Va contigo 81 de 100')
  for (const parte of ['Habilidades', 'Experiencia', 'Cercanía', 'Gustos']) expect(html).toContain(parte)
  expect(html).toContain('40')
  expect(html).toContain('$72 al mes')
  expect(html).toContain('Choca con Programación Web')
  expect(html).toContain('google.com/maps/dir/?api=1')
  expect(html).toContain('target="_blank"')
  expect(html).toContain('rel="noreferrer"')
  expect(html).toContain('Ver perfil')
})

test('el detalle dice «Cerca de tu casa» solo cuando el servidor lo marca', () => {
  expect(ver(<VistaDeDetalle recomendacion={sinChoque} />)).toContain('Cerca de tu casa')
  expect(ver(<VistaDeDetalle recomendacion={conChoque} />)).not.toContain('Cerca de tu casa')
})

test('el mapa codifica tildes y espacios y no lleva origen', () => {
  const html = ver(<MapaDelBarrio barrio="La Peña" />)
  expect(html).toContain('destination=La%20Pe%C3%B1a%2C%20Quito')
  expect(html).toContain('travelmode=walking')
  expect(html).not.toContain('origin=')
})

test('la vista rápida trae descripción, empleador y el enlace al detalle', () => {
  const html = ver(<VistaRapida recomendacion={sinChoque} kmDesdeUce={0.8} alCerrar={() => {}} />)
  expect(html).toContain('<dialog')
  expect(html).toContain('Una página sencilla con el menú y la ubicación.')
  expect(html).toContain('Cafetería La Gasca')
  expect(html).toContain('href="/negocios/2"')
  expect(html).toContain('href="/trabajo/2"')
  expect(html).toContain('Cerrar')
})

test('tareas actuales deja fuera los trabajos terminados', () => {
  const html = ver(<TareasActuales trabajos={[trabajoDe('POR_EMPEZAR'), trabajoDe('TERMINADO')]} />)
  expect(html).toContain('Tareas actuales')
  expect(html).toContain('cada mar')
  expect(html).toContain('$72 al mes')
  const vacio = ver(<TareasActuales trabajos={[trabajoDe('TERMINADO')]} />)
  expect(vacio).toContain('No tienes tareas actuales')
})

test('el negocio sin notas dice «Sin notas todavía» y muestra seguridad sin dirección', () => {
  const html = ver(<VistaDeNegocio negocio={negocio} />)
  expect(html).toContain('Sin notas todavía')
  expect(html).toContain('Explica todo al inicio')
  expect(html).toContain('Paga el mismo día')
  expect(html).toContain('Correo')
  expect(html).toContain('Confirmado')
  expect(html).toContain('Identidad')
  expect(html).toContain('Revisada')
  expect(html).toContain('Dirección')
  expect(html).toContain('En revisión')
  expect(html).not.toContain('Calle de ejemplo')
})
