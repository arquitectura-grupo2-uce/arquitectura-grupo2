-- Datos de ejemplo para la base `cuentas` (PostgreSQL).
-- Son los mismos datos y los mismos ids de datos/datos-ejemplo.sql, repartidos.
-- Los catálogos fijos ya vienen en las migraciones V2 y V7.
-- Solo carga los datos si la tabla cuenta está vacía; repetir no duplica ni pisa datos.

BEGIN;

DO $datos$
BEGIN
  IF EXISTS (SELECT 1 FROM cuenta) THEN
    RAISE NOTICE 'La base cuentas ya tiene datos; no se recargan los datos de ejemplo.';
  ELSE

-- 1. Cuentas ficticias (4 estudiantes y 4 empleadores)
INSERT INTO cuenta (id, rol, nombre, correo, correo_verificado, foto_url) OVERRIDING SYSTEM VALUE VALUES
  (1, 'ESTUDIANTE', 'Mateo Paredes',  'mparedes.demo@uce.edu.ec',      true, 'https://placehold.co/200x200?text=MP'),
  (2, 'ESTUDIANTE', 'Camila Morales', 'cmorales.demo@uce.edu.ec',      true, 'https://placehold.co/200x200?text=CM'),
  (3, 'ESTUDIANTE', 'Diego Salazar',  'dsalazar.demo@uce.edu.ec',      true, 'https://placehold.co/200x200?text=DS'),
  (4, 'ESTUDIANTE', 'Valeria Torres', 'vtorres.demo@uce.edu.ec',       true, 'https://placehold.co/200x200?text=VT'),
  (5, 'EMPLEADOR',  'Lucia Herrera',  'lucia.libreria.demo@correo.ec', true, 'https://placehold.co/200x200?text=LH'),
  (6, 'EMPLEADOR',  'Carlos Vega',    'carlos.cafe.demo@correo.ec',    true, 'https://placehold.co/200x200?text=CV'),
  (7, 'EMPLEADOR',  'Sofia Andrade',  'sofia.mini.demo@correo.ec',     true, 'https://placehold.co/200x200?text=SA'),
  (8, 'EMPLEADOR',  'Andres Mena',    'andres.estudio.demo@correo.ec', true, 'https://placehold.co/200x200?text=AM')
ON CONFLICT (id) DO NOTHING;

-- 2. Perfiles de estudiantes
INSERT INTO estudiante (cuenta_id, carrera, semestre, fecha_nacimiento, sector) VALUES
  (1, 'Sistemas de Información', 7, DATE '2004-05-14', 'La Gasca'),
  (2, 'Pedagogía',               4, DATE '2005-09-22', 'Miraflores'),
  (3, 'Comunicación',            5, DATE '2004-11-03', 'La Floresta'),
  (4, 'Sistemas de Información', 3, DATE '2006-02-18', 'La Gasca')
ON CONFLICT (cuenta_id) DO NOTHING;

-- 3. Horario de clases (casos que caben, chocan y se tocan en el borde)
INSERT INTO clase (id, estudiante_id, dia, desde, hasta, materia) OVERRIDING SYSTEM VALUE VALUES
  (1, 1, 'LUNES',     '08:00', '10:00', 'Arquitectura de Software'),
  (2, 1, 'MARTES',    '10:00', '12:00', 'Bases de Datos'),
  (3, 1, 'MIERCOLES', '08:00', '10:00', 'Redes de Computadoras'),
  (4, 2, 'LUNES',     '09:00', '11:00', 'Didáctica General'),
  (5, 2, 'JUEVES',    '14:00', '16:00', 'Evaluación Educativa'),
  (6, 3, 'VIERNES',   '08:00', '11:00', 'Producción Audiovisual'),
  (7, 4, 'MARTES',    '07:00', '09:00', 'Programación I'),
  (8, 4, 'JUEVES',    '09:00', '11:00', 'Estructuras de Datos')
ON CONFLICT (id) DO NOTHING;

-- 4. Habilidades de estudiantes
INSERT INTO estudiante_habilidad (estudiante_id, habilidad, orden) VALUES
  (1, 'Computadoras', 1), (1, 'Páginas web', 2), (1, 'Bases de datos', 3),
  (2, 'Dar clases', 1),   (2, 'Lectura', 2),     (2, 'Redacción', 3),
  (3, 'Fotografía', 1),   (3, 'Redes sociales', 2), (3, 'Audio', 3),
  (4, 'Computadoras', 1), (4, 'Excel', 2),       (4, 'Redes', 3)
ON CONFLICT (estudiante_id, habilidad) DO NOTHING;

-- 5. Elecciones del juego (6 rondas por estudiante)
INSERT INTO eleccion (estudiante_id, ronda, gusto) VALUES
  (1, 1, 'ARREGLAR'),  (1, 2, 'CREAR'),     (1, 3, 'ARREGLAR'), (1, 4, 'ORGANIZAR'), (1, 5, 'CREAR'),     (1, 6, 'ARREGLAR'),
  (2, 1, 'ENSENAR'),  (2, 2, 'ORGANIZAR'), (2, 3, 'ATENDER'),  (2, 4, 'ENSENAR'),   (2, 5, 'CREAR'), (2, 6, 'ORGANIZAR'),
  (3, 1, 'ARREGLAR'), (3, 2, 'CREAR'),     (3, 3, 'ARREGLAR'), (3, 4, 'ORGANIZAR'), (3, 5, 'CREAR'), (3, 6, 'ATENDER'),
  (4, 1, 'ORGANIZAR'), (4, 2, 'ARREGLAR'),  (4, 3, 'ORGANIZAR'),(4, 4, 'CREAR'),     (4, 5, 'ATENDER'),   (4, 6, 'ARREGLAR')
ON CONFLICT (estudiante_id, ronda) DO NOTHING;

-- 6. 4 negocios con perfil completo
INSERT INTO negocio (cuenta_id, nombre, tipo, barrio, direccion, revision_identidad, revision_direccion) VALUES
  (5, 'Librería Central Demo',   'Librería',   'La Gasca',    'Av. América N21-45 y La Gasca',     'REVISADA',    'REVISADA'),
  (6, 'Café del Parque Demo',    'Cafetería',  'Miraflores',  'Calle Ramírez Dávalos N14-30',      'REVISADA',    'EN_REVISION'),
  (7, 'Minimarket Norte Demo',   'Minimarket', 'La Floresta', 'Av. 12 de Octubre N24-110',         'EN_REVISION', 'NO_PEDIDA'),
  (8, 'Cafetería Cultural Demo', 'Cafetería',  'La Floresta', 'Av. Coruña N27-18 y Orellana',      'REVISADA',    'REVISADA')
ON CONFLICT (cuenta_id) DO NOTHING;

-- 7. Rasgos de negocios
INSERT INTO negocio_rasgo (negocio_id, tipo, valor) VALUES
  (5, 'ESTILO', 'EXPLICA_AL_INICIO'),   (5, 'ESTILO', 'TRANQUILO'),           (5, 'ESTILO', 'ENSENA_DESDE_CERO'), (5, 'ESTILO', 'HORARIO_CONVERSABLE'), (5, 'ESTILO', 'A_TU_RITMO'), (5, 'PROMESA', 'FALTAR_EN_EXAMENES'), (5, 'BUSCA_AYUDA', 'Organizar libros'),
  (6, 'ESTILO', 'EXPLICA_AL_INICIO'),   (6, 'ESTILO', 'TRANQUILO'),           (6, 'ESTILO', 'ENSENA_DESDE_CERO'), (6, 'ESTILO', 'HORARIO_CONVERSABLE'), (6, 'ESTILO', 'EN_EQUIPO'),           (6, 'PROMESA', 'DA_ALMUERZO'),        (6, 'BUSCA_AYUDA', 'Atención y redes'),
  (7, 'ESTILO', 'EXPLICA_AL_INICIO'),   (7, 'ESTILO', 'CON_MOVIMIENTO'),      (7, 'ESTILO', 'BUSCA_EXPERIENCIA'), (7, 'ESTILO', 'HORARIO_FIJO'),        (7, 'ESTILO', 'A_TU_RITMO'),        (7, 'PROMESA', 'PAGA_EL_MISMO_DIA'),  (7, 'BUSCA_AYUDA', 'Inventario'),
  (8, 'ESTILO', 'DEJA_DESCUBRIR'),      (8, 'ESTILO', 'CON_MOVIMIENTO'),      (8, 'ESTILO', 'BUSCA_EXPERIENCIA'), (8, 'ESTILO', 'HORARIO_CONVERSABLE'), (8, 'ESTILO', 'EN_EQUIPO'),      (8, 'PROMESA', 'DA_ALMUERZO'),        (8, 'BUSCA_AYUDA', 'Audio y eventos')
ON CONFLICT (negocio_id, tipo, valor) DO NOTHING;

-- 8. Ajustar secuencias
    PERFORM setval(pg_get_serial_sequence('cuenta', 'id'), (SELECT COALESCE(MAX(id), 1) FROM cuenta));
    PERFORM setval(pg_get_serial_sequence('clase', 'id'), (SELECT COALESCE(MAX(id), 1) FROM clase));
  END IF;
END
$datos$;

COMMIT;
