import { Navigate, Route, Routes } from 'react-router'
import { useSesion } from '../hooks/useSesion'
import { CrearPerfil } from '../paginas/cuentas/CrearPerfil'
import { Cuentas } from '../paginas/cuentas/Cuentas'
import { EnConstruccion } from '../paginas/EnConstruccion'
import { PlantillaConMenu } from '../plantillas/PlantillaConMenu'

const rutasDeEstudiante = (
  <>
    <Route index element={<EnConstruccion titulo="Inicio" tarjeta="CAM-21" />} />
    <Route path="trabajo" element={<EnConstruccion titulo="Trabajo" tarjeta="CAM-21" />} />
    <Route path="aceptados" element={<EnConstruccion titulo="Aceptados" tarjeta="CAM-25" />} />
    <Route path="historial" element={<EnConstruccion titulo="Historial" tarjeta="CAM-25" />} />
    <Route path="perfil" element={<EnConstruccion titulo="Mi perfil" tarjeta="CAM-29" />} />
  </>
)

const rutasDeEmpleador = (
  <>
    <Route index element={<EnConstruccion titulo="Inicio" tarjeta="CAM-22" />} />
    <Route path="postulantes" element={<EnConstruccion titulo="Postulantes" tarjeta="CAM-22" />} />
    <Route path="equipo" element={<EnConstruccion titulo="Equipo" tarjeta="CAM-22" />} />
    <Route path="negocio" element={<EnConstruccion titulo="Negocio" tarjeta="CAM-22" />} />
  </>
)

export function Rutas() {
  const sesion = useSesion()
  if (!sesion) return <Cuentas />
  if (sesion.cuenta.rol === 'ESTUDIANTE' && !sesion.perfilCompleto) {
    return <CrearPerfil sesion={sesion} />
  }
  return (
    <Routes>
      <Route element={<PlantillaConMenu sesion={sesion} />}>
        {sesion.cuenta.rol === 'ESTUDIANTE' ? rutasDeEstudiante : rutasDeEmpleador}
        <Route path="*" element={<Navigate to="/" replace />} />
      </Route>
    </Routes>
  )
}
