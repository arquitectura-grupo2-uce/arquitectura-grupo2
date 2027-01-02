-- CAM-38: completa los catálogos fijos sin tocar los valores que ya cargó V2.
-- Las carreras y los tipos de negocio salen de las pantallas 06 y 11 del Figma.
-- Las habilidades salen de la pantalla 07 y los 18 sectores adicionales de Quito
-- estaban antes solo en datos/datos-ejemplo.sql.
-- Cada inserción revisa con NOT EXISTS para que una base existente se actualice
-- sin borrar ni duplicar datos (por ejemplo, si ya tenía los barrios de ejemplo).

-- 1. Habilidades nuevas de la pantalla 07 del Figma.
INSERT INTO habilidad (nombre)
SELECT v.nombre FROM (VALUES
  ('Programación'),
  ('Facturación'),
  ('Inventario'),
  ('Cuentas'),
  ('Ventas'),
  ('Atención al público'),
  ('Enseñar'),
  ('Matemática'),
  ('Inglés'),
  ('Video'),
  ('Primeros auxilios'),
  ('Orden de fichas')
) AS v(nombre)
WHERE NOT EXISTS (SELECT 1 FROM habilidad x WHERE x.nombre = v.nombre);

-- 2. Carreras nuevas del Figma. Las tres de V2 conservan su orden (1 a 3).
INSERT INTO carrera (nombre, orden)
SELECT v.nombre, v.orden FROM (VALUES
  ('Computación', 4),
  ('Contabilidad y Auditoría', 5),
  ('Administración', 6),
  ('Enfermería', 7),
  ('Otra carrera', 8)
) AS v(nombre, orden)
WHERE NOT EXISTS (SELECT 1 FROM carrera x WHERE x.nombre = v.nombre);

-- 3. Habilidades de cada carrera nueva, en el orden de las etiquetas del Figma.
INSERT INTO carrera_habilidad (carrera_nombre, habilidad_nombre, orden)
SELECT v.carrera_nombre, v.habilidad_nombre, v.orden FROM (VALUES
  ('Computación', 'Computadoras', 1),
  ('Computación', 'Páginas web', 2),
  ('Computación', 'Excel', 3),
  ('Computación', 'Bases de datos', 4),
  ('Computación', 'Programación', 5),
  ('Computación', 'Redes', 6),

  ('Contabilidad y Auditoría', 'Facturación', 1),
  ('Contabilidad y Auditoría', 'Inventario', 2),
  ('Contabilidad y Auditoría', 'Cuentas', 3),
  ('Contabilidad y Auditoría', 'Ventas', 4),
  ('Contabilidad y Auditoría', 'Excel', 5),
  ('Contabilidad y Auditoría', 'Matemática', 6),

  ('Administración', 'Inventario', 1),
  ('Administración', 'Cuentas', 2),
  ('Administración', 'Ventas', 3),
  ('Administración', 'Atención al público', 4),
  ('Administración', 'Excel', 5),
  ('Administración', 'Matemática', 6),

  ('Enfermería', 'Atención al público', 1),
  ('Enfermería', 'Lectura', 2),
  ('Enfermería', 'Inglés', 3),
  ('Enfermería', 'Primeros auxilios', 4),
  ('Enfermería', 'Orden de fichas', 5),

  ('Otra carrera', 'Matemática', 1),
  ('Otra carrera', 'Lectura', 2),
  ('Otra carrera', 'Inglés', 3),
  ('Otra carrera', 'Enseñar', 4),
  ('Otra carrera', 'Atención al público', 5)
) AS v(carrera_nombre, habilidad_nombre, orden)
WHERE NOT EXISTS (SELECT 1 FROM carrera_habilidad x WHERE x.carrera_nombre = v.carrera_nombre AND x.habilidad_nombre = v.habilidad_nombre);

-- 4. Tipos de negocio nuevos del Figma. Los tres de V2 conservan su orden (1 a 3).
INSERT INTO tipo_negocio (nombre, orden)
SELECT v.nombre, v.orden FROM (VALUES
  ('Academia', 4),
  ('Consultorio', 5),
  ('Farmacia', 6),
  ('Oficina', 7),
  ('Taller', 8),
  ('Otro', 9)
) AS v(nombre, orden)
WHERE NOT EXISTS (SELECT 1 FROM tipo_negocio x WHERE x.nombre = v.nombre);

-- 5. Los 18 sectores adicionales de Quito alrededor de la UCE (completan los 21 con
-- los 3 de V2). Fuente de coordenadas: OpenStreetMap (Nominatim), consultado el
-- 2026-12-26. Distancias (km_desde_uce) calculadas con la fórmula de Haversine
-- respecto a la UCE (-0.1995, -78.5042).
INSERT INTO barrio (nombre, latitud, longitud, km_desde_uce, orden)
SELECT v.nombre, v.latitud, v.longitud, v.km_desde_uce, v.orden FROM (VALUES
  ('Santa Clara',       -0.2009742, -78.4972326, 0.79,  4),
  ('Belisario Quevedo', -0.19523,   -78.50035,   0.64,  5),
  ('La Comuna',         -0.1900074, -78.5099809, 1.24,  6),
  ('Las Casas',         -0.190091,  -78.5062259, 1.07,  7),
  ('La Mariscal',       -0.2070478, -78.4952303, 1.30,  8),
  ('El Girón',          -0.2080132, -78.4895217, 1.89,  9),
  ('El Ejido',          -0.2094018, -78.497199,  1.35, 10),
  ('La Alameda',        -0.2147518, -78.5019026, 1.72, 11),
  ('San Juan',          -0.20903,   -78.5171,    1.78, 12),
  ('Toctiuco',          -0.209138,  -78.522203,  2.27, 13),
  ('El Dorado',         -0.2183907, -78.4964106, 2.27, 14),
  ('San Blas',          -0.2195796, -78.5052372, 2.24, 15),
  ('Iñaquito',          -0.1825751, -78.4705617, 4.19, 16),
  ('La Carolina',       -0.190368,  -78.4855008, 2.31, 17),
  ('La Pradera',        -0.194099,  -78.4895669, 1.73, 18),
  ('Rumipamba',         -0.1703282, -78.5160354, 3.50, 19),
  ('Granda Centeno',    -0.1741283, -78.495791,  2.97, 20),
  ('González Suárez',   -0.1974752, -78.4790736, 2.80, 21)
) AS v(nombre, latitud, longitud, km_desde_uce, orden)
WHERE NOT EXISTS (SELECT 1 FROM barrio x WHERE x.nombre = v.nombre);
