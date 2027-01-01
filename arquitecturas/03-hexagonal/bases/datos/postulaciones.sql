-- Datos de ejemplo para la base `postulaciones` (PostgreSQL).
-- Son los mismos datos y los mismos ids de datos/datos-ejemplo.sql, repartidos.
-- Incluye el horario de los trabajos aceptados que siguen activos
-- (el trabajo terminado ya liberó su horario, igual que en Emparejamiento).
-- Solo carga los datos si la tabla postulacion está vacía; repetir no duplica ni pisa datos.

BEGIN;

DO $datos$
BEGIN
  IF EXISTS (SELECT 1 FROM postulacion) THEN
    RAISE NOTICE 'La base postulaciones ya tiene datos; no se recargan los datos de ejemplo.';
  ELSE

-- 1. Postulaciones (afinidad_total = habilidades + experiencia + cercania + gustos)
INSERT INTO postulacion (
  id, oferta_id, estudiante_id, estado,
  afinidad_total, afinidad_habilidades, afinidad_experiencia, afinidad_cercania, afinidad_gustos
) OVERRIDING SYSTEM VALUE VALUES
  (1, 1, 1, 'ENVIADA',   79, 20, 25, 19, 15),
  (2, 4, 2, 'ACEPTADA',  60, 12, 20, 18, 10),
  (3, 3, 3, 'ACEPTADA',  98, 40, 25, 18, 15),
  (4, 6, 2, 'ENVIADA',   86, 40, 12, 19, 15),
  (5, 5, 1, 'RECHAZADA', 44, 12, 12, 12, 8),
  (6, 7, 1, 'ENVIADA',   86, 40, 12, 19, 15),
  (7, 8, 4, 'ENVIADA',   69, 20, 20, 18, 11),
  (8, 20, 3, 'ACEPTADA', 75, 40, 12, 12, 11)
ON CONFLICT (id) DO NOTHING;

-- 2. Trabajos (TERMINADO, EN_CURSO y POR_EMPEZAR)
INSERT INTO trabajo (id, postulacion_id, estado, creado_en, iniciado_en, terminado_en) OVERRIDING SYSTEM VALUE VALUES
  (1, 2, 'TERMINADO',   TIMESTAMPTZ '2026-11-01 10:00:00-05', TIMESTAMPTZ '2026-11-04 14:00:00-05', TIMESTAMPTZ '2026-11-28 18:00:00-05'),
  (2, 3, 'EN_CURSO',    TIMESTAMPTZ '2026-12-01 10:00:00-05', TIMESTAMPTZ '2026-12-07 10:00:00-05', NULL),
  (3, 8, 'POR_EMPEZAR', TIMESTAMPTZ '2026-12-20 10:00:00-05', NULL, NULL)
ON CONFLICT (id) DO NOTHING;

-- 3. Calificaciones mutuas del trabajo terminado
INSERT INTO calificacion (id, trabajo_id, autor, periodo, nota, comentario) OVERRIDING SYSTEM VALUE VALUES
  (1, 1, 'ESTUDIANTE', '2026-11', 5, 'Respetaron siempre mi horario de clases y pagaron puntual.'),
  (2, 1, 'EMPLEADOR',  '2026-11', 5, 'Muy responsable y puntual con los pedidos.')
ON CONFLICT (id) DO NOTHING;

INSERT INTO calificacion_etiqueta (calificacion_id, etiqueta) VALUES
  (1, 'RESPETO_MIS_CLASES'),
  (1, 'PAGO_A_TIEMPO'),
  (1, 'BUEN_AMBIENTE'),
  (2, 'FUE_PUNTUAL'),
  (2, 'TRATA_BIEN')
ON CONFLICT (calificacion_id, etiqueta) DO NOTHING;

-- 4. Horario de los trabajos aceptados que siguen activos
--    trabajo 2: postulación 3, oferta 3 (SEMANAL LUNES 10:00-13:00), estudiante 3
--    trabajo 3: postulación 8, oferta 20 (UNICO 2027-02-20 18:00-21:00), estudiante 3
-- El trabajo 1 está TERMINADO y ya liberó su horario.
INSERT INTO horario_aceptado (trabajo_id, estudiante_id, tipo_turno, dia, fecha, desde, hasta) VALUES
  (2, 3, 'SEMANAL', 'LUNES', NULL,              '10:00', '13:00'),
  (3, 3, 'UNICO',   NULL,    DATE '2027-02-20', '18:00', '21:00')
ON CONFLICT (trabajo_id) DO NOTHING;

-- 5. Ajustar secuencias
    PERFORM setval(pg_get_serial_sequence('postulacion', 'id'), (SELECT COALESCE(MAX(id), 1) FROM postulacion));
    PERFORM setval(pg_get_serial_sequence('trabajo', 'id'), (SELECT COALESCE(MAX(id), 1) FROM trabajo));
    PERFORM setval(pg_get_serial_sequence('calificacion', 'id'), (SELECT COALESCE(MAX(id), 1) FROM calificacion));
  END IF;
END
$datos$;

COMMIT;
