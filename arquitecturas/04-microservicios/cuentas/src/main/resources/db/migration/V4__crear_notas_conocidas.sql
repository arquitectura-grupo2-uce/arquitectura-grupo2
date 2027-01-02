-- CAM-55: nota y cantidad visibles de estudiantes y negocios, publicadas por Postulaciones.
-- Cuentas las guarda en su propia tabla para no leer la base de Postulaciones
-- y para que el perfil siga viendo igual aunque Postulaciones no responda.
CREATE TABLE nota_conocida (
  tipo varchar(10) NOT NULL,
  id bigint NOT NULL,
  promedio numeric(3,1),
  cantidad integer NOT NULL DEFAULT 0,
  estudiantes_que_trabajaron integer NOT NULL DEFAULT 0,
  actualizada_en timestamp with time zone NOT NULL DEFAULT now(),
  PRIMARY KEY (tipo, id),
  CONSTRAINT ck_nota_conocida_tipo CHECK (tipo IN ('ESTUDIANTE', 'NEGOCIO')),
  CONSTRAINT ck_nota_conocida_promedio CHECK (promedio IS NULL OR (promedio >= 0 AND promedio <= 5)),
  CONSTRAINT ck_nota_conocida_cantidad CHECK (cantidad >= 0),
  CONSTRAINT ck_nota_conocida_trabajadores CHECK (estudiantes_que_trabajaron >= 0)
);
