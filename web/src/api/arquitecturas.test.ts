import { afterEach, expect, test, vi } from 'vitest'
import { arquitecturaActual, direccionDeFoto, elegirArquitectura, listarArquitecturas } from './arquitecturas'

afterEach(() => vi.unstubAllEnvs())

test('sin configurar nada responden los ejemplos', () => {
  expect(arquitecturaActual().codigo).toBe('ejemplos')
})

test('VITE_API_URL elige la arquitectura, con o sin barra final', () => {
  vi.stubEnv('VITE_API_URL', 'http://localhost:8083/v1/')
  expect(arquitecturaActual().codigo).toBe('hexagonal')
})

test('la web reconoce el monolito modular en el 8082', () => {
  vi.stubEnv('VITE_API_URL', 'http://localhost:8082/v1')
  expect(arquitecturaActual().codigo).toBe('monolito-modular')
  expect(direccionDeFoto('/fotos/a.png')).toBe('http://localhost:8082/v1/fotos/a.png')
})

test('lo elegido en la web gana a VITE_API_URL', () => {
  vi.stubEnv('VITE_API_URL', 'http://localhost:8083/v1')
  elegirArquitectura('microservicios')
  expect(arquitecturaActual().url).toBe('http://localhost:8084/v1')
})

test('las fotos subidas se piden a la API y las demás rutas no cambian', () => {
  vi.stubEnv('VITE_API_URL', 'http://localhost:8081/v1/')
  expect(direccionDeFoto('/fotos/archivo.png')).toBe('http://localhost:8081/v1/fotos/archivo.png')
  expect(direccionDeFoto('/logo.png')).toBe('/logo.png')
  expect(direccionDeFoto('https://camello.example/fotos/a.png')).toBe('https://camello.example/fotos/a.png')
})

test('una dirección desconocida se agrega a la lista', () => {
  vi.stubEnv('VITE_API_URL', 'https://camello.example/v1')
  expect(listarArquitecturas()).toHaveLength(6)
  expect(arquitecturaActual().url).toBe('https://camello.example/v1')
})
