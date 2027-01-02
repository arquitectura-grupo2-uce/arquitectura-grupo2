-- Horario de cada trabajo aceptado, guardado en la base de Postulaciones.
-- Al aceptar se revisa aquí además de Emparejamiento: el evento de una
-- aceptación anterior puede no haber llegado todavía a Emparejamiento (por
-- ejemplo, si RabbitMQ está caído), y dos negocios no pueden aceptar al mismo
-- estudiante en el mismo horario.
-- La fila se borra en cascada cuando se deshace la elección (se borra el
-- trabajo); si el trabajo termina, la consulta lo ignora igual que
-- Emparejamiento libera su bloque_ocupado.

CREATE TABLE horario_aceptado (
  trabajo_id bigint PRIMARY KEY,
  estudiante_id bigint NOT NULL,
  tipo_turno varchar(10) NOT NULL,
  dia varchar(10),
  fecha date,
  desde time NOT NULL,
  hasta time NOT NULL,
  CONSTRAINT fk_horario_aceptado_trabajo FOREIGN KEY (trabajo_id)
    REFERENCES trabajo (id) ON DELETE CASCADE,
  CONSTRAINT ck_horario_aceptado_tipo_turno CHECK (tipo_turno IN ('SEMANAL', 'UNICO')),
  CONSTRAINT ck_horario_aceptado_dia CHECK (dia IS NULL OR dia IN (
    'LUNES', 'MARTES', 'MIERCOLES', 'JUEVES', 'VIERNES', 'SABADO', 'DOMINGO'
  )),
  CONSTRAINT ck_horario_aceptado_turno CHECK (
    (tipo_turno = 'SEMANAL' AND dia IS NOT NULL AND fecha IS NULL)
    OR (tipo_turno = 'UNICO' AND dia IS NULL AND fecha IS NOT NULL)
  ),
  CONSTRAINT ck_horario_aceptado_rango CHECK (desde < hasta)
);

CREATE INDEX ix_horario_aceptado_estudiante ON horario_aceptado (estudiante_id);
