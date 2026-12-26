import { Navigate, Route, Routes } from 'react-router'
import { useSesion } from '../hooks/useSesion'
import { EntradaProvisional } from '../paginas/cuentas/EntradaProvisional'
import { EnConstruccion } from '../paginas/EnConstruccion'
import { DetalleDeTrabajo } from '../paginas/trabajos/DetalleDeTrabajo'
import { Inicio } from '../paginas/trabajos/Inicio'
import { PerfilDeNegocio } from '../paginas/trabajos/PerfilDeNegocio'
import { Trabajos } from '../paginas/trabajos/Trabajos'
import { PlantillaConMenu } from '../plantillas/PlantillaConMenu'

const rutasDeEstudiante = (
  <>
    <Route index element={<Inicio />} />
    <Route path="trabajo" element={<Trabajos />} />
    <Route path="trabajo/:ofertaId" element={<DetalleDeTrabajo />} />
    <Route path="negocios/:negocioId" element={<PerfilDeNegocio />} />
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
  if (!sesion) return <EntradaProvisional />
  return (
    <Routes>
      <Route element={<PlantillaConMenu sesion={sesion} />}>
        {sesion.cuenta.rol === 'ESTUDIANTE' ? rutasDeEstudiante : rutasDeEmpleador}
        <Route path="*" element={<Navigate to="/" replace />} />
      </Route>
    </Routes>
  )
}
