import { useEffect, useId, useRef } from 'react'
import { Boton } from '../../componentes/Boton'

interface Props {
  alCerrar: () => void
  alAceptar: () => void
}

const TERMINOS = [
  {
    titulo: 'Solo para la Central',
    texto: 'Los estudiantes entran con su correo @uce.edu.ec.',
  },
  {
    titulo: 'Las clases van primero',
    texto: 'No se ofrece un trabajo que choque con tu horario.',
  },
  {
    titulo: 'El pago es entre ustedes',
    texto: 'Camello muestra el acuerdo, pero no cobra ni guarda dinero.',
  },
  {
    titulo: 'Trato con respeto',
    texto: 'Los dos se califican. Un anuncio falso se elimina.',
  },
] as const

export function VentanaDeTerminos({ alCerrar, alAceptar }: Props) {
  const tituloId = useId()
  const ventana = useRef<HTMLDialogElement>(null)

  // Con showModal el foco no sale de la ventana, Escape la cierra y al final vuelve al enlace.
  useEffect(() => ventana.current?.showModal(), [])

  return (
    <dialog
      ref={ventana}
      className="ventana"
      aria-labelledby={tituloId}
      onClose={alCerrar}
      onClick={(evento) => {
        if (evento.target === evento.currentTarget) ventana.current?.close()
      }}
    >
      <div className="ventana-contenido">
        <div className="ventana-cabecera">
          <h2 id={tituloId}>Términos y condiciones</h2>
          <button
            type="button"
            className="ventana-cerrar"
            aria-label="Cerrar"
            onClick={() => ventana.current?.close()}
          >
            ×
          </button>
        </div>
        <dl className="lista-terminos">
          {TERMINOS.map(({ titulo, texto }) => (
            <div key={titulo}>
              <dt>{titulo}</dt>
              <dd>{texto}</dd>
            </div>
          ))}
        </dl>
        <div className="ventana-acciones">
          <Boton
            onClick={() => {
              ventana.current?.close()
              alAceptar()
            }}
          >
            Aceptar
          </Boton>
        </div>
      </div>
    </dialog>
  )
}
