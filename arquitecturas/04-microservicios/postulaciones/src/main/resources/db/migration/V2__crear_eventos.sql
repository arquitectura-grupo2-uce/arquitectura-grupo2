-- Bandeja de salida transaccional: el evento se guarda en la misma transacción
-- que el cambio de estado y el publicador lo manda por RabbitMQ después.
-- Si el broker está caído, el evento queda pendiente y se reintenta.

CREATE TABLE evento_saliente (
  id varchar(36) PRIMARY KEY,
  tipo varchar(60) NOT NULL,
  routing_key varchar(60) NOT NULL,
  cuerpo varchar NOT NULL,
  creado_en timestamp with time zone NOT NULL DEFAULT now(),
  enviado_en timestamp with time zone,
  intentos integer NOT NULL DEFAULT 0,
  ultimo_error varchar(400),
  CONSTRAINT ck_evento_saliente_intentos CHECK (intentos >= 0)
);

CREATE INDEX ix_evento_saliente_pendiente ON evento_saliente (enviado_en, creado_en);
