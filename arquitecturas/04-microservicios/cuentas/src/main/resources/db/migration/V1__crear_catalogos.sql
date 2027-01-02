-- Catálogos fijos que usan los formularios, la afinidad y la cercanía a casa.
-- El orden de cada lista es el que se muestra en la web.

CREATE TABLE gusto (
  codigo varchar(20) PRIMARY KEY,
  apariciones_en_el_juego smallint NOT NULL,
  orden smallint NOT NULL,
  CONSTRAINT uq_gusto_orden UNIQUE (orden),
  CONSTRAINT ck_gusto_codigo CHECK (codigo IN ('ARREGLAR', 'ENSENAR', 'CREAR', 'ORGANIZAR', 'ATENDER')),
  CONSTRAINT ck_gusto_apariciones CHECK (apariciones_en_el_juego >= 1),
  CONSTRAINT ck_gusto_orden CHECK (orden >= 1)
);

CREATE TABLE categoria (
  codigo varchar(30) PRIMARY KEY,
  nombre varchar(40) NOT NULL,
  gusto varchar(20) NOT NULL,
  orden smallint NOT NULL,
  CONSTRAINT uq_categoria_nombre UNIQUE (nombre),
  CONSTRAINT uq_categoria_orden UNIQUE (orden),
  CONSTRAINT fk_categoria_gusto FOREIGN KEY (gusto) REFERENCES gusto (codigo),
  CONSTRAINT ck_categoria_codigo CHECK (codigo IN (
    'SOPORTE_TECNICO', 'PAGINAS_WEB', 'ENSENANZA', 'DATOS', 'FOTO_Y_REDES',
    'BIBLIOTECA', 'INVENTARIO', 'AUDIO', 'ATENCION_AL_PUBLICO'
  )),
  CONSTRAINT ck_categoria_orden CHECK (orden >= 1)
);

CREATE TABLE tipo_negocio (
  nombre varchar(40) PRIMARY KEY,
  orden smallint NOT NULL,
  CONSTRAINT uq_tipo_negocio_orden UNIQUE (orden),
  CONSTRAINT ck_tipo_negocio_orden CHECK (orden >= 1)
);

CREATE TABLE barrio (
  nombre varchar(60) PRIMARY KEY,
  latitud double precision NOT NULL,
  longitud double precision NOT NULL,
  km_desde_uce double precision NOT NULL,
  orden smallint NOT NULL,
  CONSTRAINT uq_barrio_orden UNIQUE (orden),
  CONSTRAINT ck_barrio_latitud CHECK (latitud BETWEEN -90 AND 90),
  CONSTRAINT ck_barrio_longitud CHECK (longitud BETWEEN -180 AND 180),
  CONSTRAINT ck_barrio_km CHECK (km_desde_uce >= 0),
  CONSTRAINT ck_barrio_orden CHECK (orden >= 1)
);

CREATE TABLE carrera (
  nombre varchar(100) PRIMARY KEY,
  orden smallint NOT NULL,
  CONSTRAINT uq_carrera_orden UNIQUE (orden),
  CONSTRAINT ck_carrera_orden CHECK (orden >= 1)
);

CREATE TABLE habilidad (
  nombre varchar(24) PRIMARY KEY,
  CONSTRAINT ck_habilidad_nombre CHECK (char_length(nombre) >= 2)
);

CREATE TABLE carrera_habilidad (
  carrera_nombre varchar(100) NOT NULL,
  habilidad_nombre varchar(24) NOT NULL,
  orden smallint NOT NULL,
  PRIMARY KEY (carrera_nombre, habilidad_nombre),
  CONSTRAINT uq_carrera_habilidad_orden UNIQUE (carrera_nombre, orden),
  CONSTRAINT fk_carrera_habilidad_carrera FOREIGN KEY (carrera_nombre) REFERENCES carrera (nombre),
  CONSTRAINT fk_carrera_habilidad_habilidad FOREIGN KEY (habilidad_nombre) REFERENCES habilidad (nombre),
  CONSTRAINT ck_carrera_habilidad_orden CHECK (orden >= 1)
);
