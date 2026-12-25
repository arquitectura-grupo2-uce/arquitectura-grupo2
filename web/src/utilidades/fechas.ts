const formato = new Intl.DateTimeFormat('en-CA', {
  timeZone: 'America/Guayaquil',
  year: 'numeric',
  month: '2-digit',
  day: '2-digit',
})

/** Hoy en Quito como AAAA-MM-DD: la hora oficial del contrato es la de America/Guayaquil. */
export const fechaDeHoy = (ahora = new Date()) => formato.format(ahora)
