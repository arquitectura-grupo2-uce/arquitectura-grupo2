INSERT INTO hexagonal_postulaciones.horario_aceptado (
  trabajo_id, estudiante_id, tipo_turno, dia, fecha, desde, hasta
)
SELECT trabajo_id, estudiante_id, tipo_turno, dia, fecha, desde, hasta
FROM hexagonal_emparejamiento.bloque_ocupado
ON CONFLICT (trabajo_id) DO NOTHING;
