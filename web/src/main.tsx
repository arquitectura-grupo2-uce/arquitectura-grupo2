import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { App } from './app/App'
import './estilos/variables.css'
import './estilos/base.css'
import './estilos/componentes.css'
import './estilos/plantilla.css'
import './estilos/trabajos.css'

createRoot(document.getElementById('raiz')!).render(
  <StrictMode>
    <App />
  </StrictMode>,
)
