-- Datos de ejemplo para desarrollo, pruebas y exposición (CAM-18).
-- Todos los nombres, correos y negocios son ficticios (sin datos de personas reales).
--
-- Carga con un solo comando contra PostgreSQL en ejecución (con migraciones V1-V6 aplicadas):
--   Get-Content datos\datos-ejemplo.sql -Raw -Encoding UTF8 | docker exec -i camello-db psql -U camello -d camello -v ON_ERROR_STOP=1
--
-- Barrios:
-- V2__cargar_catalogos.sql ya incluye 3 barrios base (La Gasca, Miraflores, La Floresta).
-- Antes de aprobar/cerrar CAM-18, agregar aqui los 18 sectores restantes de Quito con sus
-- coordenadas verificadas y la fuente (por ejemplo, OpenStreetMap o Google Maps).

BEGIN;

-- 0. 18 sectores adicionales alrededor de la UCE (completan los 21 junto con los 3 de V2__cargar_catalogos.sql).
-- Fuente de coordenadas: OpenStreetMap (Nominatim), consultado el 2026-12-26.
-- Distancias (km_desde_uce) calculadas con la fórmula de Haversine respecto a UCE (-0.1995, -78.5042).
INSERT INTO barrio (nombre, latitud, longitud, km_desde_uce, orden) VALUES
  ('Santa Clara',       -0.2009742, -78.4972326, 0.79,  4),
  ('Belisario Quevedo', -0.1856482, -78.5323275, 3.49,  5),
  ('La Comuna',         -0.1900074, -78.5099809, 1.24,  6),
  ('Las Casas',         -0.190091,  -78.5062259, 1.07,  7),
  ('La Mariscal',       -0.2070478, -78.4952303, 1.30,  8),
  ('El Girón',          -0.2080132, -78.4895217, 1.89,  9),
  ('El Ejido',          -0.2094018, -78.497199,  1.35, 10),
  ('La Alameda',        -0.2147518, -78.5019026, 1.72, 11),
  ('San Juan',          -0.2099033, -78.5259131, 2.68, 12),
  ('Toctiuco',          -0.2091637, -78.5221325, 2.27, 13),
  ('El Dorado',         -0.2183907, -78.4964106, 2.27, 14),
  ('San Blas',          -0.2195796, -78.5052372, 2.24, 15),
  ('Iñaquito',          -0.1825751, -78.4705617, 4.19, 16),
  ('La Carolina',       -0.190368,  -78.4855008, 2.31, 17),
  ('La Pradera',        -0.194099,  -78.4895669, 1.73, 18),
  ('Rumipamba',         -0.1703282, -78.5160354, 3.50, 19),
  ('Granda Centeno',    -0.1741283, -78.495791,  2.97, 20),
  ('González Suárez',   -0.1974752, -78.4790736, 2.80, 21)
ON CONFLICT (nombre) DO NOTHING;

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
  (2, 1, 'ENSENAR'),   (2, 2, 'ORGANIZAR'), (2, 3, 'ENSENAR'),  (2, 4, 'ATENDER'),   (2, 5, 'ORGANIZAR'), (2, 6, 'ENSENAR'),
  (3, 1, 'CREAR'),     (3, 2, 'ARREGLAR'),  (3, 3, 'CREAR'),    (3, 4, 'ATENDER'),   (3, 5, 'CREAR'),     (3, 6, 'ARREGLAR'),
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
  (5, 'ESTILO', 'EXPLICA_AL_INICIO'),   (5, 'ESTILO', 'HORARIO_CONVERSABLE'), (5, 'PROMESA', 'FALTAR_EN_EXAMENES'), (5, 'BUSCA_AYUDA', 'Organizar libros'),
  (6, 'ESTILO', 'EN_EQUIPO'),           (6, 'ESTILO', 'TRANQUILO'),           (6, 'PROMESA', 'DA_ALMUERZO'),        (6, 'BUSCA_AYUDA', 'Atención y redes'),
  (7, 'ESTILO', 'A_TU_RITMO'),          (7, 'ESTILO', 'HORARIO_FIJO'),        (7, 'PROMESA', 'PAGA_EL_MISMO_DIA'),  (7, 'BUSCA_AYUDA', 'Inventario'),
  (8, 'ESTILO', 'DEJA_DESCUBRIR'),      (8, 'ESTILO', 'CON_MOVIMIENTO'),      (8, 'PROMESA', 'DA_ALMUERZO'),        (8, 'BUSCA_AYUDA', 'Audio y eventos')
ON CONFLICT (negocio_id, tipo, valor) DO NOTHING;

-- 8. 20 ofertas (semanales y únicas; cubren libre, choque, borde exacto y cerrada)
INSERT INTO oferta (
  id, negocio_id, titulo, descripcion, categoria, tipo_turno, dia, fecha,
  desde, hasta, pago_por_dia, forma_de_pago, estado, foto_url
) OVERRIDING SYSTEM VALUE VALUES
  (1,  5, 'Soporte de computadoras por la tarde',       'Mantenimiento básico de equipos, instalación de programas y revisión de red.',       'SOPORTE_TECNICO',     'SEMANAL', 'LUNES',     NULL,              '14:00', '18:00', 22.00, 'TRANSFERENCIA', 'PUBLICADA', NULL),
  (2,  5, 'Ordenar catálogo digital de libros',         'Actualizar inventario en hojas de cálculo y revisar códigos en sistema interno.',    'BIBLIOTECA',          'SEMANAL', 'LUNES',     NULL,              '09:00', '12:00', 18.00, 'EFECTIVO',      'PUBLICADA', NULL),
  (3,  6, 'Apoyo en fotografía para menú y redes',      'Tomar fotos de productos nuevos y preparar publicaciones semanales.',                'FOTO_Y_REDES',        'SEMANAL', 'LUNES',     NULL,              '10:00', '13:00', 25.00, 'TRANSFERENCIA', 'PUBLICADA', NULL),
  (4,  6, 'Ayuda en barra y atención al cliente',       'Atención en caja y apoyo en pedidos durante el turno de la tarde.',                  'ATENCION_AL_PUBLICO', 'SEMANAL', 'MIERCOLES', NULL,              '14:00', '18:00', 20.00, 'EFECTIVO',      'CERRADA',   NULL),
  (5,  7, 'Conteo único de inventario mensual',         'Apoyo puntual para conteo de mercadería en bodega y registro de diferencias.',       'INVENTARIO',          'UNICO',   NULL,        DATE '2027-01-16', '09:00', '13:00', 30.00, 'EFECTIVO',      'PUBLICADA', NULL),
  (6,  5, 'Refuerzo de lectura para taller infantil',   'Acompañamiento grupal en lectura guiada para niños en el espacio cultural.',         'ENSENANZA',           'SEMANAL', 'SABADO',    NULL,              '09:00', '12:00', 21.00, 'TRANSFERENCIA', 'PUBLICADA', NULL),
  (7,  5, 'Ajuste de página web de la librería',        'Actualizar catálogo de libros y corregir enlaces en la página informativa.',         'PAGINAS_WEB',         'SEMANAL', 'MARTES',    NULL,              '14:00', '18:00', 26.00, 'TRANSFERENCIA', 'PUBLICADA', NULL),
  (8,  6, 'Registro diario de ventas en Excel',         'Pasar facturas y cerrar cuadro de ingresos del día en hoja de cálculo.',             'DATOS',               'SEMANAL', 'JUEVES',    NULL,              '10:00', '12:00', 16.00, 'EFECTIVO',      'PUBLICADA', NULL),
  (9,  7, 'Reorganización de perchas y etiquetas',      'Ordenar productos por categoría y verificar precios visibles en góndolas.',          'INVENTARIO',          'SEMANAL', 'VIERNES',   NULL,              '14:00', '18:00', 19.00, 'EFECTIVO',      'PUBLICADA', NULL),
  (10, 8, 'Apoyo de sonido en charla cultural',         'Preparar micrófonos, cables y nivel de audio para presentación de libro.',           'AUDIO',               'UNICO',   NULL,        DATE '2027-01-23', '17:00', '21:00', 28.00, 'TRANSFERENCIA', 'PUBLICADA', NULL),
  (11, 8, 'Edición de historias para Instagram',        'Crear piezas gráficas breves y programar contenido del fin de semana.',              'FOTO_Y_REDES',        'SEMANAL', 'MIERCOLES', NULL,              '10:00', '13:00', 22.00, 'TRANSFERENCIA', 'PUBLICADA', NULL),
  (12, 5, 'Clasificación de textos universitarios',     'Separar libros por facultad y colocar etiquetas de estantería.',                     'BIBLIOTECA',          'SEMANAL', 'JUEVES',    NULL,              '08:00', '11:00', 17.00, 'EFECTIVO',      'PUBLICADA', NULL),
  (13, 6, 'Atención de mesas en tarde de café',         'Tomar pedidos, servir bebidas y mantener ordenadas las mesas del local.',           'ATENCION_AL_PUBLICO', 'SEMANAL', 'VIERNES',   NULL,              '15:00', '19:00', 20.00, 'EFECTIVO',      'PUBLICADA', NULL),
  (14, 7, 'Actualización de base de proveedores',       'Verificar contactos y precios de proveedores locales en tabla digital.',             'DATOS',               'UNICO',   NULL,        DATE '2027-01-30', '09:00', '12:00', 24.00, 'TRANSFERENCIA', 'PUBLICADA', NULL),
  (15, 8, 'Limpieza y prueba de equipos de audio',      'Revisar consolas, parlantes y cables antes del evento mensual.',                     'AUDIO',               'SEMANAL', 'SABADO',    NULL,              '13:00', '16:00', 23.00, 'EFECTIVO',      'PUBLICADA', NULL),
  (16, 5, 'Taller de redacción básica para jóvenes',    'Guiar ejercicios de ortografía y escritura de correos formales.',                    'ENSENANZA',           'UNICO',   NULL,        DATE '2027-02-06', '09:00', '12:00', 25.00, 'TRANSFERENCIA', 'PUBLICADA', NULL),
  (17, 6, 'Configuración de red Wi-Fi del local',       'Revisar cobertura del router y configurar red separada para clientes.',              'SOPORTE_TECNICO',     'UNICO',   NULL,        DATE '2027-01-19', '08:00', '10:00', 24.00, 'EFECTIVO',      'PUBLICADA', NULL),
  (18, 7, 'Carga de fotos para catálogo en línea',      'Tomar fotos simples de productos nuevos y subirlas a la lista web.',                 'PAGINAS_WEB',         'SEMANAL', 'DOMINGO',   NULL,              '10:00', '13:00', 22.00, 'TRANSFERENCIA', 'PUBLICADA', NULL),
  (19, 8, 'Recepción de asistentes en feria local',     'Dar la bienvenida, entregar programas y orientar a los visitantes.',                 'ATENCION_AL_PUBLICO', 'UNICO',   NULL,        DATE '2027-02-13', '14:00', '18:00', 26.00, 'EFECTIVO',      'PUBLICADA', NULL),
  (20, 8, 'Apoyo en transmisión de recital acústico',   'Grabar audio de referencia y revisar transmisión durante dos horas.',                'AUDIO',               'UNICO',   NULL,        DATE '2027-02-20', '18:00', '21:00', 29.00, 'TRANSFERENCIA', 'CERRADA',   NULL)
ON CONFLICT (id) DO NOTHING;

-- 9. Habilidades y tareas de ejemplo
INSERT INTO oferta_habilidad (oferta_id, habilidad, orden) VALUES
  (1, 'Computadoras', 1), (1, 'Redes', 2),
  (2, 'Excel', 1),
  (3, 'Fotografía', 1), (3, 'Redes sociales', 2),
  (5, 'Excel', 1),
  (6, 'Dar clases', 1), (6, 'Lectura', 2),
  (7, 'Páginas web', 1),
  (8, 'Excel', 1), (8, 'Bases de datos', 2),
  (10, 'Audio', 1),
  (11, 'Fotografía', 1), (11, 'Redes sociales', 2),
  (17, 'Redes', 1), (17, 'Computadoras', 2),
  (18, 'Páginas web', 1), (18, 'Fotografía', 2),
  (20, 'Audio', 1)
ON CONFLICT (oferta_id, habilidad) DO NOTHING;

INSERT INTO oferta_tarea (oferta_id, orden, descripcion) VALUES
  (1, 1, 'Revisar encendido y velocidad de equipos de caja'),
  (1, 2, 'Verificar conexión a la red interna'),
  (2, 1, 'Ingresar nuevos títulos al inventario en Excel'),
  (3, 1, 'Tomar 10 fotos de bebidas y postres'),
  (5, 1, 'Contar productos de estantería principal'),
  (6, 1, 'Guiar la actividad de lectura de 90 minutos'),
  (10, 1, 'Probar micrófonos y parlantes antes del inicio')
ON CONFLICT (oferta_id, orden) DO NOTHING;

-- 10. Postulaciones (afinidad_total = habilidades + experiencia + cercania + gustos)
INSERT INTO postulacion (
  id, oferta_id, estudiante_id, estado,
  afinidad_total, afinidad_habilidades, afinidad_experiencia, afinidad_cercania, afinidad_gustos
) OVERRIDING SYSTEM VALUE VALUES
  (1, 1, 1, 'ENVIADA',   89, 36, 20, 19, 14),
  (2, 4, 2, 'ACEPTADA',  82, 32, 18, 20, 12),
  (3, 3, 3, 'ACEPTADA',  91, 38, 19, 19, 15),
  (4, 6, 2, 'ENVIADA',   87, 36, 20, 18, 13),
  (5, 5, 1, 'RECHAZADA', 62, 24, 15, 14, 9),
  (6, 7, 1, 'ENVIADA',   85, 35, 18, 19, 13),
  (7, 8, 4, 'ENVIADA',   78, 30, 16, 18, 14),
  (8, 20, 3, 'ACEPTADA', 88, 36, 20, 18, 14)
ON CONFLICT (id) DO NOTHING;

-- 11. Trabajos (TERMINADO, EN_CURSO y POR_EMPEZAR)
INSERT INTO trabajo (id, postulacion_id, estado, creado_en, iniciado_en, terminado_en) OVERRIDING SYSTEM VALUE VALUES
  (1, 2, 'TERMINADO',   TIMESTAMPTZ '2026-11-01 10:00:00-05', TIMESTAMPTZ '2026-11-04 14:00:00-05', TIMESTAMPTZ '2026-11-28 18:00:00-05'),
  (2, 3, 'EN_CURSO',    TIMESTAMPTZ '2026-12-01 10:00:00-05', TIMESTAMPTZ '2026-12-07 10:00:00-05', NULL),
  (3, 8, 'POR_EMPEZAR', TIMESTAMPTZ '2026-12-20 10:00:00-05', NULL, NULL)
ON CONFLICT (id) DO NOTHING;

-- 12. Calificaciones mutuas del trabajo terminado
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

-- 13. Tablas de Emparejamiento
INSERT INTO oferta_guardada (estudiante_id, oferta_id) VALUES
  (1, 1),
  (1, 7),
  (2, 6),
  (3, 5),
  (4, 17)
ON CONFLICT (estudiante_id, oferta_id) DO NOTHING;

INSERT INTO bloque_ocupado (id, estudiante_id, trabajo_id, titulo, tipo_turno, dia, fecha, desde, hasta) OVERRIDING SYSTEM VALUE VALUES
  (1, 3, 2, 'Apoyo en fotografía para menú y redes', 'SEMANAL', 'LUNES', NULL,              '10:00', '13:00'),
  (2, 3, 3, 'Apoyo en transmisión de recital acústico', 'UNICO', NULL,  DATE '2027-02-20', '18:00', '21:00')
ON CONFLICT (id) DO NOTHING;

INSERT INTO experiencia (estudiante_id, categoria, cantidad) VALUES
  (1, 'SOPORTE_TECNICO', 2),
  (2, 'ATENCION_AL_PUBLICO', 1),
  (3, 'FOTO_Y_REDES', 3),
  (4, 'DATOS', 1)
ON CONFLICT (estudiante_id, categoria) DO NOTHING;

-- 14. Ajustar secuencias
SELECT setval(pg_get_serial_sequence('cuenta', 'id'), (SELECT COALESCE(MAX(id), 1) FROM cuenta));
SELECT setval(pg_get_serial_sequence('clase', 'id'), (SELECT COALESCE(MAX(id), 1) FROM clase));
SELECT setval(pg_get_serial_sequence('oferta', 'id'), (SELECT COALESCE(MAX(id), 1) FROM oferta));
SELECT setval(pg_get_serial_sequence('postulacion', 'id'), (SELECT COALESCE(MAX(id), 1) FROM postulacion));
SELECT setval(pg_get_serial_sequence('trabajo', 'id'), (SELECT COALESCE(MAX(id), 1) FROM trabajo));
SELECT setval(pg_get_serial_sequence('calificacion', 'id'), (SELECT COALESCE(MAX(id), 1) FROM calificacion));
SELECT setval(pg_get_serial_sequence('bloque_ocupado', 'id'), (SELECT COALESCE(MAX(id), 1) FROM bloque_ocupado));

COMMIT;
