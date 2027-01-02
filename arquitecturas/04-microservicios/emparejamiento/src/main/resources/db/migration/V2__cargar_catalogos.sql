-- Valores iniciales de los catálogos fijos del contrato v1.
-- Las carreras, habilidades, barrios y tipos salen de los ejemplos del contrato y de la web base.
-- Las coordenadas de los barrios son aproximadas y se verifican en CAM-18.

INSERT INTO gusto (codigo, apariciones_en_el_juego, orden) VALUES
  ('ARREGLAR', 3, 1),
  ('ENSENAR', 2, 2),
  ('CREAR', 2, 3),
  ('ORGANIZAR', 3, 4),
  ('ATENDER', 2, 5);

INSERT INTO categoria (codigo, nombre, gusto, orden) VALUES
  ('SOPORTE_TECNICO', 'Soporte técnico', 'ARREGLAR', 1),
  ('PAGINAS_WEB', 'Páginas web', 'CREAR', 2),
  ('ENSENANZA', 'Enseñanza', 'ENSENAR', 3),
  ('DATOS', 'Datos', 'ORGANIZAR', 4),
  ('FOTO_Y_REDES', 'Foto y redes', 'CREAR', 5),
  ('BIBLIOTECA', 'Biblioteca', 'ORGANIZAR', 6),
  ('INVENTARIO', 'Inventario', 'ORGANIZAR', 7),
  ('AUDIO', 'Audio', 'ARREGLAR', 8),
  ('ATENCION_AL_PUBLICO', 'Atención al público', 'ATENDER', 9);

INSERT INTO tipo_negocio (nombre, orden) VALUES
  ('Librería', 1),
  ('Cafetería', 2),
  ('Minimarket', 3);

INSERT INTO barrio (nombre, latitud, longitud, km_desde_uce, orden) VALUES
  ('La Gasca', -0.192, -78.501, 0.8, 1),
  ('Miraflores', -0.205, -78.508, 1.0, 2),
  ('La Floresta', -0.2085, -78.483, 3.1, 3);

INSERT INTO carrera (nombre, orden) VALUES
  ('Sistemas de Información', 1),
  ('Pedagogía', 2),
  ('Comunicación', 3);

INSERT INTO habilidad (nombre) VALUES
  ('Computadoras'),
  ('Redes'),
  ('Páginas web'),
  ('Excel'),
  ('Bases de datos'),
  ('Dar clases'),
  ('Redacción'),
  ('Lectura'),
  ('Fotografía'),
  ('Redes sociales'),
  ('Audio');

INSERT INTO carrera_habilidad (carrera_nombre, habilidad_nombre, orden) VALUES
  ('Sistemas de Información', 'Computadoras', 1),
  ('Sistemas de Información', 'Redes', 2),
  ('Sistemas de Información', 'Páginas web', 3),
  ('Sistemas de Información', 'Excel', 4),
  ('Sistemas de Información', 'Bases de datos', 5),
  ('Pedagogía', 'Dar clases', 1),
  ('Pedagogía', 'Redacción', 2),
  ('Pedagogía', 'Lectura', 3),
  ('Comunicación', 'Fotografía', 1),
  ('Comunicación', 'Redes sociales', 2),
  ('Comunicación', 'Audio', 3);
