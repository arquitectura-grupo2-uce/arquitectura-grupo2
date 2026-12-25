import type { components } from '../api/tipos'
import { expect, test } from 'vitest'
import { clasesDeUnDia, diaDeLaSemana, diasDelMes, trabajosDeUnDia } from './calendario'

type Trabajo = components['schemas']['Trabajo']

const trabajo = (turno: Trabajo['oferta']['turno'], estado: Trabajo['estado'] = 'POR_EMPEZAR'): Trabajo =>
  ({
    id: 1,
    estado,
    oferta: {
      id: 1,
      titulo: 'Inventario',
      turno,
      barrio: 'La Gasca',
      pagoPorDia: 12,
      pagoMensualEstimado: 48,
    },
    estudiante: { id: 1, nombre: 'Dani', fotoUrl: '/logo.png' },
    direccion: 'Calle de ejemplo',
    puedoCalificar: false,
  }) as Trabajo

test('el día de la semana sale de la fecha sin correrse', () => {
  expect(diaDeLaSemana('2027-01-16')).toBe('SABADO')
  expect(diaDeLaSemana('2026-12-28')).toBe('LUNES')
})

test('el mes trae todas sus fechas en orden', () => {
  const enero = diasDelMes(2027, 1)
  expect(enero).toHaveLength(31)
  expect(enero[0]).toBe('2027-01-01')
  expect(enero.at(-1)).toBe('2027-01-31')
  expect(diasDelMes(2027, 2).at(-1)).toBe('2027-02-28')
})

test('las clases y los trabajos semanales ocurren cada semana ese día', () => {
  const clases = [{ dia: 'LUNES' as const, desde: '09:00', hasta: '11:00', materia: 'Programación Web' }]
  expect(clasesDeUnDia('2026-12-28', clases)).toHaveLength(1)
  expect(clasesDeUnDia('2026-12-29', clases)).toHaveLength(0)
  const semanal = trabajo({ tipo: 'SEMANAL', dia: 'LUNES', desde: '10:00', hasta: '13:00' })
  expect(trabajosDeUnDia('2026-12-28', [semanal])).toHaveLength(1)
  expect(trabajosDeUnDia('2027-01-04', [semanal])).toHaveLength(1)
  expect(trabajosDeUnDia('2026-12-29', [semanal])).toHaveLength(0)
})

test('un semanal terminado no se repite, pero un único terminado queda en su fecha', () => {
  const semanalTerminado = trabajo({ tipo: 'SEMANAL', dia: 'LUNES', desde: '10:00', hasta: '13:00' }, 'TERMINADO')
  expect(trabajosDeUnDia('2026-12-28', [semanalTerminado])).toHaveLength(0)
  expect(trabajosDeUnDia('2027-01-04', [semanalTerminado])).toHaveLength(0)
  const unicoTerminado = trabajo({ tipo: 'UNICO', fecha: '2027-01-16', desde: '09:00', hasta: '13:00' }, 'TERMINADO')
  expect(trabajosDeUnDia('2027-01-16', [unicoTerminado])).toHaveLength(1)
})

test('un trabajo de un solo día ocurre solo en su fecha', () => {
  const unico = trabajo({ tipo: 'UNICO', fecha: '2027-01-16', desde: '09:00', hasta: '13:00' })
  expect(trabajosDeUnDia('2027-01-16', [unico])).toHaveLength(1)
  expect(trabajosDeUnDia('2027-01-23', [unico])).toHaveLength(0)
  expect(trabajosDeUnDia('2027-01-09', [unico])).toHaveLength(0)
})
