-- Bandeja de salida transaccional e idempotencia de eventos recibidos.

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

CREATE TABLE evento_procesado (
  evento_id varchar(36) PRIMARY KEY,
  tipo varchar(60) NOT NULL,
  procesado_en timestamp with time zone NOT NULL DEFAULT now()
);
