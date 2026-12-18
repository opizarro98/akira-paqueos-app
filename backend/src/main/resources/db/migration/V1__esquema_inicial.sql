-- =====================================================================
-- AKIRA PARQUEOS - Esquema inicial
-- PostgreSQL 17
-- Convenciones:
--   * PK: BIGINT GENERATED ALWAYS AS IDENTITY
--   * Dinero: NUMERIC(12,2)  |  Fechas: TIMESTAMPTZ
--   * Enumeraciones: VARCHAR + CHECK (mapeadas con EnumType.STRING en JPA)
--   * Campos de auditoría: creado_en, creado_por, actualizado_en, actualizado_por
--   * version: control de concurrencia optimista (@Version)
--   * Registros financieros y de auditoría: no se eliminan (triggers)
-- =====================================================================

CREATE EXTENSION IF NOT EXISTS btree_gist;

-- ---------------------------------------------------------------------
-- Funciones utilitarias
-- ---------------------------------------------------------------------
CREATE OR REPLACE FUNCTION fn_bloquear_eliminacion() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'No se permite eliminar registros de la tabla %', TG_TABLE_NAME
        USING ERRCODE = 'restrict_violation';
END;
$$ LANGUAGE plpgsql;

CREATE OR REPLACE FUNCTION fn_bloquear_modificacion() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'Los registros de la tabla % son inmutables', TG_TABLE_NAME
        USING ERRCODE = 'restrict_violation';
END;
$$ LANGUAGE plpgsql;

-- =====================================================================
-- 1. EMPRESAS Y PARQUEADEROS
-- =====================================================================
CREATE TABLE empresas (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    razon_social        VARCHAR(200) NOT NULL,
    nombre_comercial    VARCHAR(200) NOT NULL,
    ruc                 VARCHAR(20)  NOT NULL,
    direccion           VARCHAR(300),
    telefono            VARCHAR(30),
    email               VARCHAR(150),
    logo_url            VARCHAR(500),
    activo              BOOLEAN      NOT NULL DEFAULT TRUE,
    version             BIGINT       NOT NULL DEFAULT 0,
    creado_en           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    creado_por          VARCHAR(100),
    actualizado_en      TIMESTAMPTZ,
    actualizado_por     VARCHAR(100),
    CONSTRAINT uq_empresas_ruc UNIQUE (ruc)
);

CREATE TABLE parqueaderos (
    id                    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    empresa_id            BIGINT       NOT NULL REFERENCES empresas (id),
    codigo                VARCHAR(20)  NOT NULL,
    nombre_comercial      VARCHAR(200) NOT NULL,
    ruc                   VARCHAR(20),
    direccion             VARCHAR(300) NOT NULL,
    telefono              VARCHAR(30),
    email                 VARCHAR(150),
    logo_url              VARCHAR(500),
    zona_horaria          VARCHAR(50)  NOT NULL DEFAULT 'America/Guayaquil',
    capacidad_total       INTEGER      NOT NULL,
    espacios_disponibles  INTEGER      NOT NULL,
    activo                BOOLEAN      NOT NULL DEFAULT TRUE,
    version               BIGINT       NOT NULL DEFAULT 0,
    creado_en             TIMESTAMPTZ  NOT NULL DEFAULT now(),
    creado_por            VARCHAR(100),
    actualizado_en        TIMESTAMPTZ,
    actualizado_por       VARCHAR(100),
    CONSTRAINT uq_parqueaderos_empresa_codigo UNIQUE (empresa_id, codigo),
    CONSTRAINT ck_parqueaderos_capacidad CHECK (capacidad_total > 0),
    CONSTRAINT ck_parqueaderos_disponibles CHECK (espacios_disponibles BETWEEN 0 AND capacidad_total)
);
CREATE INDEX ix_parqueaderos_empresa ON parqueaderos (empresa_id);

CREATE TABLE parqueaderos_configuracion (
    parqueadero_id          BIGINT       PRIMARY KEY REFERENCES parqueaderos (id),
    abierto_24h             BOOLEAN      NOT NULL DEFAULT FALSE,
    hora_apertura           TIME,
    hora_cierre             TIME,
    tolerancia_salida_min   INTEGER      NOT NULL DEFAULT 10,   -- minutos para salir después de pagar
    prefijo_ticket          VARCHAR(10)  NOT NULL DEFAULT 'T',
    prefijo_comprobante     VARCHAR(10)  NOT NULL DEFAULT 'C',
    moneda                  CHAR(3)      NOT NULL DEFAULT 'USD',
    ticket_ancho_mm         SMALLINT     NOT NULL DEFAULT 80,
    ticket_mostrar_logo     BOOLEAN      NOT NULL DEFAULT TRUE,
    ticket_mostrar_qr       BOOLEAN      NOT NULL DEFAULT TRUE,
    ticket_mostrar_barras   BOOLEAN      NOT NULL DEFAULT FALSE,
    ticket_mensaje          VARCHAR(500),
    ticket_pie              VARCHAR(500),
    version                 BIGINT       NOT NULL DEFAULT 0,
    creado_en               TIMESTAMPTZ  NOT NULL DEFAULT now(),
    creado_por              VARCHAR(100),
    actualizado_en          TIMESTAMPTZ,
    actualizado_por         VARCHAR(100),
    CONSTRAINT ck_pconf_ancho CHECK (ticket_ancho_mm IN (58, 80)),
    CONSTRAINT ck_pconf_tolerancia CHECK (tolerancia_salida_min >= 0),
    CONSTRAINT ck_pconf_horario CHECK (abierto_24h OR (hora_apertura IS NOT NULL AND hora_cierre IS NOT NULL))
);

-- Secuencias por parqueadero (numeración de tickets y comprobantes).
-- Se incrementan con UPDATE ... RETURNING dentro de la transacción (bloqueo de fila).
CREATE TABLE secuencias (
    parqueadero_id  BIGINT      NOT NULL REFERENCES parqueaderos (id),
    tipo            VARCHAR(20) NOT NULL,
    ultimo_valor    BIGINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (parqueadero_id, tipo),
    CONSTRAINT ck_secuencias_tipo CHECK (tipo IN ('TICKET', 'COMPROBANTE', 'CAJA'))
);

-- =====================================================================
-- 2. SEGURIDAD: USUARIOS, ROLES, PERMISOS, SESIONES
-- =====================================================================
CREATE TABLE usuarios (
    id                    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    username              VARCHAR(60)  NOT NULL,
    email                 VARCHAR(150) NOT NULL,
    password_hash         VARCHAR(100) NOT NULL,
    nombres               VARCHAR(100) NOT NULL,
    apellidos             VARCHAR(100) NOT NULL,
    identificacion        VARCHAR(20),
    telefono              VARCHAR(30),
    activo                BOOLEAN      NOT NULL DEFAULT TRUE,
    bloqueado             BOOLEAN      NOT NULL DEFAULT FALSE,
    intentos_fallidos     INTEGER      NOT NULL DEFAULT 0,
    debe_cambiar_password BOOLEAN      NOT NULL DEFAULT FALSE,
    ultimo_acceso         TIMESTAMPTZ,
    password_cambiado_en  TIMESTAMPTZ,
    version               BIGINT       NOT NULL DEFAULT 0,
    creado_en             TIMESTAMPTZ  NOT NULL DEFAULT now(),
    creado_por            VARCHAR(100),
    actualizado_en        TIMESTAMPTZ,
    actualizado_por       VARCHAR(100),
    CONSTRAINT ck_usuarios_intentos CHECK (intentos_fallidos >= 0)
);
CREATE UNIQUE INDEX uq_usuarios_username ON usuarios (lower(username));
CREATE UNIQUE INDEX uq_usuarios_email ON usuarios (lower(email));

CREATE TABLE roles (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    codigo       VARCHAR(40)  NOT NULL,
    nombre       VARCHAR(100) NOT NULL,
    descripcion  VARCHAR(300),
    alcance      VARCHAR(20)  NOT NULL DEFAULT 'PARQUEADERO',
    sistema      BOOLEAN      NOT NULL DEFAULT FALSE,   -- roles del sistema no se eliminan
    activo       BOOLEAN      NOT NULL DEFAULT TRUE,
    version      BIGINT       NOT NULL DEFAULT 0,
    creado_en    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    creado_por   VARCHAR(100),
    actualizado_en  TIMESTAMPTZ,
    actualizado_por VARCHAR(100),
    CONSTRAINT uq_roles_codigo UNIQUE (codigo),
    CONSTRAINT ck_roles_alcance CHECK (alcance IN ('GLOBAL', 'PARQUEADERO'))
);

CREATE TABLE permisos (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    codigo       VARCHAR(60)  NOT NULL,
    nombre       VARCHAR(150) NOT NULL,
    modulo       VARCHAR(40)  NOT NULL,
    descripcion  VARCHAR(300),
    CONSTRAINT uq_permisos_codigo UNIQUE (codigo)
);

CREATE TABLE rol_permisos (
    rol_id      BIGINT NOT NULL REFERENCES roles (id) ON DELETE CASCADE,
    permiso_id  BIGINT NOT NULL REFERENCES permisos (id),
    PRIMARY KEY (rol_id, permiso_id)
);
CREATE INDEX ix_rol_permisos_permiso ON rol_permisos (permiso_id);

-- Asignación de rol a un usuario en un parqueadero.
-- parqueadero_id NULL => rol de alcance GLOBAL (ej. SUPER_ADMIN).
CREATE TABLE usuario_roles (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id      BIGINT      NOT NULL REFERENCES usuarios (id),
    rol_id          BIGINT      NOT NULL REFERENCES roles (id),
    parqueadero_id  BIGINT      REFERENCES parqueaderos (id),
    activo          BOOLEAN     NOT NULL DEFAULT TRUE,
    creado_en       TIMESTAMPTZ NOT NULL DEFAULT now(),
    creado_por      VARCHAR(100),
    CONSTRAINT uq_usuario_roles UNIQUE NULLS NOT DISTINCT (usuario_id, rol_id, parqueadero_id)
);
CREATE INDEX ix_usuario_roles_usuario ON usuario_roles (usuario_id);
CREATE INDEX ix_usuario_roles_parqueadero ON usuario_roles (parqueadero_id);

-- Control de sesiones (refresh tokens). Se guarda solo el hash del token.
CREATE TABLE sesiones_usuario (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id          BIGINT       NOT NULL REFERENCES usuarios (id),
    refresh_token_hash  VARCHAR(128) NOT NULL,
    ip                  VARCHAR(45),
    user_agent          VARCHAR(300),
    creado_en           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    expira_en           TIMESTAMPTZ  NOT NULL,
    ultimo_uso          TIMESTAMPTZ,
    revocado_en         TIMESTAMPTZ,
    motivo_revocacion   VARCHAR(100),
    CONSTRAINT uq_sesiones_token UNIQUE (refresh_token_hash)
);
CREATE INDEX ix_sesiones_usuario_activas ON sesiones_usuario (usuario_id) WHERE revocado_en IS NULL;

CREATE TABLE password_reset_tokens (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id  BIGINT       NOT NULL REFERENCES usuarios (id),
    token_hash  VARCHAR(128) NOT NULL,
    creado_en   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    expira_en   TIMESTAMPTZ  NOT NULL,
    usado_en    TIMESTAMPTZ,
    ip          VARCHAR(45),
    CONSTRAINT uq_password_reset_token UNIQUE (token_hash)
);
CREATE INDEX ix_password_reset_usuario ON password_reset_tokens (usuario_id);

-- =====================================================================
-- 3. CATÁLOGOS
-- =====================================================================
CREATE TABLE tipos_vehiculo (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    codigo       VARCHAR(30)  NOT NULL,
    nombre       VARCHAR(100) NOT NULL,
    descripcion  VARCHAR(300),
    icono        VARCHAR(50),
    orden        SMALLINT     NOT NULL DEFAULT 0,
    activo       BOOLEAN      NOT NULL DEFAULT TRUE,
    version      BIGINT       NOT NULL DEFAULT 0,
    creado_en    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    creado_por   VARCHAR(100),
    actualizado_en  TIMESTAMPTZ,
    actualizado_por VARCHAR(100),
    CONSTRAINT uq_tipos_vehiculo_codigo UNIQUE (codigo)
);

CREATE TABLE metodos_pago (
    id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    codigo               VARCHAR(30)  NOT NULL,
    nombre               VARCHAR(100) NOT NULL,
    categoria            VARCHAR(20)  NOT NULL,
    requiere_referencia  BOOLEAN      NOT NULL DEFAULT FALSE,
    permite_vuelto       BOOLEAN      NOT NULL DEFAULT FALSE,
    orden                SMALLINT     NOT NULL DEFAULT 0,
    activo               BOOLEAN      NOT NULL DEFAULT TRUE,
    version              BIGINT       NOT NULL DEFAULT 0,
    creado_en            TIMESTAMPTZ  NOT NULL DEFAULT now(),
    creado_por           VARCHAR(100),
    actualizado_en       TIMESTAMPTZ,
    actualizado_por      VARCHAR(100),
    CONSTRAINT uq_metodos_pago_codigo UNIQUE (codigo),
    CONSTRAINT ck_metodos_pago_categoria CHECK (categoria IN ('EFECTIVO', 'TARJETA', 'TRANSFERENCIA', 'OTRO'))
);

CREATE TABLE configuraciones (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    parqueadero_id  BIGINT       REFERENCES parqueaderos (id),   -- NULL = parámetro global
    clave           VARCHAR(100) NOT NULL,
    valor           TEXT         NOT NULL,
    tipo_dato       VARCHAR(20)  NOT NULL DEFAULT 'STRING',
    descripcion     VARCHAR(300),
    editable        BOOLEAN      NOT NULL DEFAULT TRUE,
    version         BIGINT       NOT NULL DEFAULT 0,
    creado_en       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    creado_por      VARCHAR(100),
    actualizado_en  TIMESTAMPTZ,
    actualizado_por VARCHAR(100),
    CONSTRAINT uq_configuraciones UNIQUE NULLS NOT DISTINCT (parqueadero_id, clave),
    CONSTRAINT ck_configuraciones_tipo CHECK (tipo_dato IN ('STRING', 'INTEGER', 'DECIMAL', 'BOOLEAN', 'JSON'))
);

-- =====================================================================
-- 4. ESPACIOS Y CLIENTES
-- =====================================================================
CREATE TABLE espacios_parqueadero (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    parqueadero_id    BIGINT      NOT NULL REFERENCES parqueaderos (id),
    codigo            VARCHAR(20) NOT NULL,
    tipo_vehiculo_id  BIGINT      REFERENCES tipos_vehiculo (id),   -- NULL = cualquier tipo
    nivel             VARCHAR(20),
    estado            VARCHAR(20) NOT NULL DEFAULT 'LIBRE',
    activo            BOOLEAN     NOT NULL DEFAULT TRUE,
    version           BIGINT      NOT NULL DEFAULT 0,
    creado_en         TIMESTAMPTZ NOT NULL DEFAULT now(),
    creado_por        VARCHAR(100),
    actualizado_en    TIMESTAMPTZ,
    actualizado_por   VARCHAR(100),
    CONSTRAINT uq_espacios_codigo UNIQUE (parqueadero_id, codigo),
    CONSTRAINT ck_espacios_estado CHECK (estado IN ('LIBRE', 'OCUPADO', 'RESERVADO', 'INHABILITADO'))
);
CREATE INDEX ix_espacios_parqueadero_estado ON espacios_parqueadero (parqueadero_id, estado);

CREATE TABLE clientes (
    id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    empresa_id           BIGINT       NOT NULL REFERENCES empresas (id),
    tipo_identificacion  VARCHAR(20)  NOT NULL DEFAULT 'CEDULA',
    identificacion       VARCHAR(20)  NOT NULL,
    nombres              VARCHAR(200) NOT NULL,
    email                VARCHAR(150),
    telefono             VARCHAR(30),
    direccion            VARCHAR(300),
    activo               BOOLEAN      NOT NULL DEFAULT TRUE,
    version              BIGINT       NOT NULL DEFAULT 0,
    creado_en            TIMESTAMPTZ  NOT NULL DEFAULT now(),
    creado_por           VARCHAR(100),
    actualizado_en       TIMESTAMPTZ,
    actualizado_por      VARCHAR(100),
    CONSTRAINT uq_clientes_identificacion UNIQUE (empresa_id, identificacion),
    CONSTRAINT ck_clientes_tipo_id CHECK (tipo_identificacion IN ('CEDULA', 'RUC', 'PASAPORTE', 'CONSUMIDOR_FINAL'))
);

-- =====================================================================
-- 5. TARIFAS
--   tarifas: cabecera con vigencia por parqueadero y tipo de vehículo.
--   tarifa_detalles: reglas configurables (tramos, nocturna, diaria...).
--   Ejemplo "cada hora o fracción $1.00":
--     TRAMO desde 0 min, hasta NULL, unidad 60 min, valor 1.00, redondeo ARRIBA
-- =====================================================================
CREATE TABLE tarifas (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    parqueadero_id      BIGINT        NOT NULL REFERENCES parqueaderos (id),
    tipo_vehiculo_id    BIGINT        NOT NULL REFERENCES tipos_vehiculo (id),
    nombre              VARCHAR(100)  NOT NULL,
    descripcion         VARCHAR(300),
    tolerancia_minutos  INTEGER       NOT NULL DEFAULT 0,      -- tiempo gratuito inicial
    valor_minimo        NUMERIC(12,2) NOT NULL DEFAULT 0,      -- tarifa mínima
    tope_diario         NUMERIC(12,2),                         -- máximo por cada 24 h
    vigente_desde       TIMESTAMPTZ   NOT NULL,
    vigente_hasta       TIMESTAMPTZ,
    activo              BOOLEAN       NOT NULL DEFAULT TRUE,
    version             BIGINT        NOT NULL DEFAULT 0,
    creado_en           TIMESTAMPTZ   NOT NULL DEFAULT now(),
    creado_por          VARCHAR(100),
    actualizado_en      TIMESTAMPTZ,
    actualizado_por     VARCHAR(100),
    CONSTRAINT ck_tarifas_tolerancia CHECK (tolerancia_minutos >= 0),
    CONSTRAINT ck_tarifas_minimo CHECK (valor_minimo >= 0),
    CONSTRAINT ck_tarifas_tope CHECK (tope_diario IS NULL OR tope_diario > 0),
    CONSTRAINT ck_tarifas_vigencia CHECK (vigente_hasta IS NULL OR vigente_hasta > vigente_desde),
    -- Una sola tarifa activa vigente por parqueadero/tipo de vehículo en cualquier instante
    CONSTRAINT ex_tarifas_vigencia EXCLUDE USING gist (
        parqueadero_id WITH =,
        tipo_vehiculo_id WITH =,
        tstzrange(vigente_desde, vigente_hasta, '[)') WITH &&
    ) WHERE (activo)
);
CREATE INDEX ix_tarifas_busqueda ON tarifas (parqueadero_id, tipo_vehiculo_id, vigente_desde DESC);

CREATE TABLE tarifa_detalles (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tarifa_id       BIGINT        NOT NULL REFERENCES tarifas (id) ON DELETE CASCADE,
    tipo_regla      VARCHAR(20)   NOT NULL,
    orden           SMALLINT      NOT NULL DEFAULT 0,
    minutos_desde   INTEGER       NOT NULL DEFAULT 0,
    minutos_hasta   INTEGER,
    unidad_minutos  INTEGER       NOT NULL,          -- 60 = hora, 30 = media hora, 15 = fracción, 1440 = día
    valor_unidad    NUMERIC(12,2) NOT NULL,
    redondeo        VARCHAR(15)   NOT NULL DEFAULT 'ARRIBA',
    hora_inicio     TIME,                            -- para reglas NOCTURNA / ESPECIAL
    hora_fin        TIME,
    dias_semana     VARCHAR(20),                     -- ej. '1,2,3,4,5' (ISO: 1 = lunes)
    descripcion     VARCHAR(200),
    CONSTRAINT ck_tdet_tipo CHECK (tipo_regla IN ('TRAMO', 'NOCTURNA', 'DIARIA', 'ESPECIAL')),
    CONSTRAINT ck_tdet_redondeo CHECK (redondeo IN ('ARRIBA', 'ABAJO', 'PROPORCIONAL')),
    CONSTRAINT ck_tdet_unidad CHECK (unidad_minutos > 0),
    CONSTRAINT ck_tdet_valor CHECK (valor_unidad >= 0),
    CONSTRAINT ck_tdet_rango CHECK (minutos_desde >= 0 AND (minutos_hasta IS NULL OR minutos_hasta > minutos_desde)),
    CONSTRAINT ck_tdet_horario CHECK (tipo_regla NOT IN ('NOCTURNA') OR (hora_inicio IS NOT NULL AND hora_fin IS NOT NULL))
);
CREATE INDEX ix_tarifa_detalles_tarifa ON tarifa_detalles (tarifa_id, orden);

-- =====================================================================
-- 6. TICKETS
-- =====================================================================
CREATE TABLE tickets (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    parqueadero_id      BIGINT        NOT NULL REFERENCES parqueaderos (id),
    numero              VARCHAR(30)   NOT NULL,
    codigo_qr           UUID          NOT NULL DEFAULT gen_random_uuid(),
    placa               VARCHAR(15)   NOT NULL,
    tipo_vehiculo_id    BIGINT        NOT NULL REFERENCES tipos_vehiculo (id),
    tarifa_id           BIGINT        NOT NULL REFERENCES tarifas (id),
    espacio_id          BIGINT        REFERENCES espacios_parqueadero (id),
    cliente_id          BIGINT        REFERENCES clientes (id),
    estado              VARCHAR(15)   NOT NULL DEFAULT 'ACTIVO',
    fecha_ingreso       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    fecha_salida        TIMESTAMPTZ,
    minutos_permanencia INTEGER,
    valor_calculado     NUMERIC(12,2),
    valor_descuento     NUMERIC(12,2) NOT NULL DEFAULT 0,
    valor_total         NUMERIC(12,2),
    usuario_ingreso_id  BIGINT        NOT NULL REFERENCES usuarios (id),
    usuario_salida_id   BIGINT        REFERENCES usuarios (id),
    observaciones       VARCHAR(500),
    anulado_por         BIGINT        REFERENCES usuarios (id),
    anulado_en          TIMESTAMPTZ,
    motivo_anulacion    VARCHAR(300),
    version             BIGINT        NOT NULL DEFAULT 0,
    creado_en           TIMESTAMPTZ   NOT NULL DEFAULT now(),
    creado_por          VARCHAR(100),
    actualizado_en      TIMESTAMPTZ,
    actualizado_por     VARCHAR(100),
    CONSTRAINT uq_tickets_numero UNIQUE (parqueadero_id, numero),
    CONSTRAINT uq_tickets_qr UNIQUE (codigo_qr),
    CONSTRAINT ck_tickets_estado CHECK (estado IN ('ACTIVO', 'PAGADO', 'FINALIZADO', 'ANULADO')),
    CONSTRAINT ck_tickets_placa CHECK (placa = upper(placa) AND placa ~ '^[A-Z0-9-]{3,15}$'),
    CONSTRAINT ck_tickets_salida CHECK (fecha_salida IS NULL OR fecha_salida >= fecha_ingreso),
    CONSTRAINT ck_tickets_valores CHECK (
        (valor_calculado IS NULL OR valor_calculado >= 0) AND valor_descuento >= 0 AND (valor_total IS NULL OR valor_total >= 0)),
    CONSTRAINT ck_tickets_anulacion CHECK (
        estado <> 'ANULADO' OR (anulado_por IS NOT NULL AND anulado_en IS NOT NULL AND motivo_anulacion IS NOT NULL))
);
-- Regla crítica: una placa no puede tener dos tickets activos en el mismo parqueadero
CREATE UNIQUE INDEX uq_tickets_placa_activa ON tickets (parqueadero_id, placa) WHERE estado = 'ACTIVO';
-- Un espacio no puede estar asignado a dos tickets activos
CREATE UNIQUE INDEX uq_tickets_espacio_activo ON tickets (espacio_id) WHERE estado = 'ACTIVO' AND espacio_id IS NOT NULL;
CREATE INDEX ix_tickets_parq_estado_ingreso ON tickets (parqueadero_id, estado, fecha_ingreso DESC);
CREATE INDEX ix_tickets_placa ON tickets (placa);
CREATE INDEX ix_tickets_parq_salida ON tickets (parqueadero_id, fecha_salida) WHERE fecha_salida IS NOT NULL;

-- Copia inmutable de la tarifa vigente al momento del ingreso
CREATE TABLE tickets_tarifas_snapshot (
    ticket_id             BIGINT        PRIMARY KEY REFERENCES tickets (id),
    tarifa_id             BIGINT        NOT NULL REFERENCES tarifas (id),
    tarifa_nombre         VARCHAR(100)  NOT NULL,
    tipo_vehiculo_codigo  VARCHAR(30)   NOT NULL,
    tolerancia_minutos    INTEGER       NOT NULL,
    valor_minimo          NUMERIC(12,2) NOT NULL,
    tope_diario           NUMERIC(12,2),
    detalles              JSONB         NOT NULL,
    creado_en             TIMESTAMPTZ   NOT NULL DEFAULT now()
);

-- =====================================================================
-- 7. DESCUENTOS
-- =====================================================================
CREATE TABLE descuentos (
    id                     BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    parqueadero_id         BIGINT        REFERENCES parqueaderos (id),   -- NULL = todos
    codigo                 VARCHAR(30)   NOT NULL,
    nombre                 VARCHAR(100)  NOT NULL,
    tipo                   VARCHAR(20)   NOT NULL,
    valor                  NUMERIC(12,2) NOT NULL,
    requiere_autorizacion  BOOLEAN       NOT NULL DEFAULT TRUE,
    vigente_desde          TIMESTAMPTZ,
    vigente_hasta          TIMESTAMPTZ,
    activo                 BOOLEAN       NOT NULL DEFAULT TRUE,
    version                BIGINT        NOT NULL DEFAULT 0,
    creado_en              TIMESTAMPTZ   NOT NULL DEFAULT now(),
    creado_por             VARCHAR(100),
    actualizado_en         TIMESTAMPTZ,
    actualizado_por        VARCHAR(100),
    CONSTRAINT uq_descuentos_codigo UNIQUE NULLS NOT DISTINCT (parqueadero_id, codigo),
    CONSTRAINT ck_descuentos_tipo CHECK (tipo IN ('PORCENTAJE', 'MONTO_FIJO', 'MINUTOS_GRATIS')),
    CONSTRAINT ck_descuentos_valor CHECK (valor > 0 AND (tipo <> 'PORCENTAJE' OR valor <= 100))
);

-- =====================================================================
-- 8. CAJAS (sesiones de caja)
-- =====================================================================
CREATE TABLE cajas (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    parqueadero_id          BIGINT        NOT NULL REFERENCES parqueaderos (id),
    numero                  VARCHAR(30)   NOT NULL,
    usuario_id              BIGINT        NOT NULL REFERENCES usuarios (id),   -- cajero
    estado                  VARCHAR(15)   NOT NULL DEFAULT 'ABIERTA',
    fecha_apertura          TIMESTAMPTZ   NOT NULL DEFAULT now(),
    monto_inicial           NUMERIC(12,2) NOT NULL,
    observaciones_apertura  VARCHAR(500),
    fecha_cierre            TIMESTAMPTZ,
    version                 BIGINT        NOT NULL DEFAULT 0,
    creado_en               TIMESTAMPTZ   NOT NULL DEFAULT now(),
    creado_por              VARCHAR(100),
    actualizado_en          TIMESTAMPTZ,
    actualizado_por         VARCHAR(100),
    CONSTRAINT uq_cajas_numero UNIQUE (parqueadero_id, numero),
    CONSTRAINT ck_cajas_estado CHECK (estado IN ('ABIERTA', 'CERRADA')),
    CONSTRAINT ck_cajas_monto CHECK (monto_inicial >= 0),
    CONSTRAINT ck_cajas_cierre CHECK ((estado = 'ABIERTA' AND fecha_cierre IS NULL) OR (estado = 'CERRADA' AND fecha_cierre IS NOT NULL))
);
-- Un cajero no puede tener dos cajas abiertas en el mismo parqueadero
CREATE UNIQUE INDEX uq_cajas_abierta_usuario ON cajas (parqueadero_id, usuario_id) WHERE estado = 'ABIERTA';
CREATE INDEX ix_cajas_parq_fecha ON cajas (parqueadero_id, fecha_apertura DESC);

-- =====================================================================
-- 9. PAGOS
-- =====================================================================
CREATE TABLE pagos (
    id                        BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    parqueadero_id            BIGINT        NOT NULL REFERENCES parqueaderos (id),
    ticket_id                 BIGINT        NOT NULL REFERENCES tickets (id),
    caja_id                   BIGINT        NOT NULL REFERENCES cajas (id),
    numero_comprobante        VARCHAR(30)   NOT NULL,
    idempotency_key           VARCHAR(64)   NOT NULL,
    cliente_id                BIGINT        REFERENCES clientes (id),
    subtotal                  NUMERIC(12,2) NOT NULL,
    descuento_id              BIGINT        REFERENCES descuentos (id),
    valor_descuento           NUMERIC(12,2) NOT NULL DEFAULT 0,
    descuento_autorizado_por  BIGINT        REFERENCES usuarios (id),
    total                     NUMERIC(12,2) NOT NULL,
    estado                    VARCHAR(15)   NOT NULL DEFAULT 'CONFIRMADO',
    fecha_pago                TIMESTAMPTZ   NOT NULL DEFAULT now(),
    usuario_id                BIGINT        NOT NULL REFERENCES usuarios (id),
    anulado_por               BIGINT        REFERENCES usuarios (id),
    anulado_en                TIMESTAMPTZ,
    motivo_anulacion          VARCHAR(300),
    version                   BIGINT        NOT NULL DEFAULT 0,
    creado_en                 TIMESTAMPTZ   NOT NULL DEFAULT now(),
    creado_por                VARCHAR(100),
    actualizado_en            TIMESTAMPTZ,
    actualizado_por           VARCHAR(100),
    CONSTRAINT uq_pagos_idempotency UNIQUE (idempotency_key),
    CONSTRAINT uq_pagos_comprobante UNIQUE (parqueadero_id, numero_comprobante),
    CONSTRAINT ck_pagos_estado CHECK (estado IN ('CONFIRMADO', 'ANULADO')),
    CONSTRAINT ck_pagos_montos CHECK (subtotal >= 0 AND valor_descuento >= 0 AND total >= 0
                                      AND total = subtotal - valor_descuento),
    CONSTRAINT ck_pagos_anulacion CHECK (
        estado <> 'ANULADO' OR (anulado_por IS NOT NULL AND anulado_en IS NOT NULL AND motivo_anulacion IS NOT NULL))
);
-- No se puede registrar dos pagos confirmados para el mismo ticket
CREATE UNIQUE INDEX uq_pagos_ticket_confirmado ON pagos (ticket_id) WHERE estado = 'CONFIRMADO';
CREATE INDEX ix_pagos_caja ON pagos (caja_id);
CREATE INDEX ix_pagos_parq_fecha ON pagos (parqueadero_id, fecha_pago DESC);
CREATE INDEX ix_pagos_usuario_fecha ON pagos (usuario_id, fecha_pago DESC);

-- Un pago puede dividirse en varios métodos (ej. parte efectivo, parte tarjeta)
CREATE TABLE pagos_detalles (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    pago_id         BIGINT        NOT NULL REFERENCES pagos (id),
    metodo_pago_id  BIGINT        NOT NULL REFERENCES metodos_pago (id),
    monto           NUMERIC(12,2) NOT NULL,
    monto_recibido  NUMERIC(12,2),
    vuelto          NUMERIC(12,2) NOT NULL DEFAULT 0,
    referencia      VARCHAR(100),
    creado_en       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_pdet_monto CHECK (monto > 0),
    CONSTRAINT ck_pdet_recibido CHECK (monto_recibido IS NULL OR monto_recibido >= monto),
    CONSTRAINT ck_pdet_vuelto CHECK (vuelto >= 0 AND (monto_recibido IS NULL OR vuelto = monto_recibido - monto))
);
CREATE INDEX ix_pagos_detalles_pago ON pagos_detalles (pago_id);
CREATE INDEX ix_pagos_detalles_metodo ON pagos_detalles (metodo_pago_id);

-- =====================================================================
-- 10. MOVIMIENTOS Y CIERRES DE CAJA
-- =====================================================================
CREATE TABLE cajas_movimientos (
    id                       BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    caja_id                  BIGINT        NOT NULL REFERENCES cajas (id),
    tipo                     VARCHAR(20)   NOT NULL,
    naturaleza               VARCHAR(10)   NOT NULL,   -- ENTRADA suma, SALIDA resta
    metodo_pago_id           BIGINT        NOT NULL REFERENCES metodos_pago (id),
    monto                    NUMERIC(12,2) NOT NULL,
    pago_id                  BIGINT        REFERENCES pagos (id),
    concepto                 VARCHAR(300)  NOT NULL,
    referencia               VARCHAR(100),
    movimiento_revertido_id  BIGINT        REFERENCES cajas_movimientos (id),
    usuario_id               BIGINT        NOT NULL REFERENCES usuarios (id),
    autorizado_por           BIGINT        REFERENCES usuarios (id),
    fecha                    TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_cmov_tipo CHECK (tipo IN ('INGRESO_COBRO', 'INGRESO_MANUAL', 'EGRESO', 'RETIRO',
                                            'GASTO_OPERATIVO', 'AJUSTE', 'REVERSO')),
    CONSTRAINT ck_cmov_naturaleza CHECK (naturaleza IN ('ENTRADA', 'SALIDA')),
    CONSTRAINT ck_cmov_monto CHECK (monto > 0),
    CONSTRAINT ck_cmov_cobro CHECK (tipo <> 'INGRESO_COBRO' OR pago_id IS NOT NULL),
    CONSTRAINT ck_cmov_ajuste CHECK (tipo NOT IN ('AJUSTE', 'INGRESO_MANUAL') OR autorizado_por IS NOT NULL),
    CONSTRAINT ck_cmov_reverso CHECK (tipo <> 'REVERSO' OR movimiento_revertido_id IS NOT NULL)
);
CREATE INDEX ix_cmov_caja_fecha ON cajas_movimientos (caja_id, fecha);
CREATE INDEX ix_cmov_pago ON cajas_movimientos (pago_id);
CREATE UNIQUE INDEX uq_cmov_reverso ON cajas_movimientos (movimiento_revertido_id) WHERE movimiento_revertido_id IS NOT NULL;

CREATE TABLE cajas_cierres (
    id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    caja_id              BIGINT        NOT NULL REFERENCES cajas (id),
    saldo_inicial        NUMERIC(12,2) NOT NULL,
    total_efectivo       NUMERIC(12,2) NOT NULL DEFAULT 0,
    total_tarjeta        NUMERIC(12,2) NOT NULL DEFAULT 0,
    total_transferencia  NUMERIC(12,2) NOT NULL DEFAULT 0,
    total_otros          NUMERIC(12,2) NOT NULL DEFAULT 0,
    total_ingresos_manuales NUMERIC(12,2) NOT NULL DEFAULT 0,
    total_egresos        NUMERIC(12,2) NOT NULL DEFAULT 0,
    total_retiros        NUMERIC(12,2) NOT NULL DEFAULT 0,
    total_ajustes        NUMERIC(12,2) NOT NULL DEFAULT 0,   -- neto (+/-)
    saldo_esperado       NUMERIC(12,2) NOT NULL,             -- efectivo esperado en caja
    saldo_declarado      NUMERIC(12,2) NOT NULL,             -- arqueo: efectivo contado
    diferencia           NUMERIC(12,2) NOT NULL,             -- declarado - esperado
    detalle_arqueo       JSONB,                              -- conteo por denominación
    cantidad_tickets     INTEGER       NOT NULL DEFAULT 0,
    observaciones        VARCHAR(500),
    usuario_id           BIGINT        NOT NULL REFERENCES usuarios (id),
    supervisado_por      BIGINT        REFERENCES usuarios (id),
    fecha_cierre         TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uq_cajas_cierres_caja UNIQUE (caja_id),
    CONSTRAINT ck_ccierre_diferencia CHECK (diferencia = saldo_declarado - saldo_esperado),
    CONSTRAINT ck_ccierre_declarado CHECK (saldo_declarado >= 0)
);

-- =====================================================================
-- 11. AUDITORÍA
-- =====================================================================
CREATE TABLE auditoria (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    fecha               TIMESTAMPTZ  NOT NULL DEFAULT now(),
    usuario_id          BIGINT       REFERENCES usuarios (id),
    username            VARCHAR(60),
    parqueadero_id      BIGINT       REFERENCES parqueaderos (id),
    operacion           VARCHAR(40)  NOT NULL,
    entidad             VARCHAR(60),
    entidad_id          VARCHAR(40),
    descripcion         VARCHAR(500),
    valores_anteriores  JSONB,
    valores_nuevos      JSONB,
    ip                  VARCHAR(45),
    user_agent          VARCHAR(300),
    resultado           VARCHAR(10)  NOT NULL DEFAULT 'EXITO',
    CONSTRAINT ck_auditoria_resultado CHECK (resultado IN ('EXITO', 'FALLO'))
);
CREATE INDEX ix_auditoria_fecha ON auditoria (fecha DESC);
CREATE INDEX ix_auditoria_parq_fecha ON auditoria (parqueadero_id, fecha DESC);
CREATE INDEX ix_auditoria_usuario_fecha ON auditoria (usuario_id, fecha DESC);
CREATE INDEX ix_auditoria_entidad ON auditoria (entidad, entidad_id);
CREATE INDEX ix_auditoria_operacion ON auditoria (operacion);

-- =====================================================================
-- 12. PROTECCIÓN DE REGISTROS FINANCIEROS Y DE AUDITORÍA
-- =====================================================================
-- Auditoría: inmutable (ni UPDATE ni DELETE)
CREATE TRIGGER tg_auditoria_no_update BEFORE UPDATE ON auditoria
    FOR EACH ROW EXECUTE FUNCTION fn_bloquear_modificacion();
CREATE TRIGGER tg_auditoria_no_delete BEFORE DELETE ON auditoria
    FOR EACH ROW EXECUTE FUNCTION fn_bloquear_eliminacion();

-- Movimientos, detalles de pago, cierres y snapshots: inmutables (se corrigen con reversos)
CREATE TRIGGER tg_cmov_no_update BEFORE UPDATE ON cajas_movimientos
    FOR EACH ROW EXECUTE FUNCTION fn_bloquear_modificacion();
CREATE TRIGGER tg_cmov_no_delete BEFORE DELETE ON cajas_movimientos
    FOR EACH ROW EXECUTE FUNCTION fn_bloquear_eliminacion();
CREATE TRIGGER tg_pdet_no_update BEFORE UPDATE ON pagos_detalles
    FOR EACH ROW EXECUTE FUNCTION fn_bloquear_modificacion();
CREATE TRIGGER tg_pdet_no_delete BEFORE DELETE ON pagos_detalles
    FOR EACH ROW EXECUTE FUNCTION fn_bloquear_eliminacion();
CREATE TRIGGER tg_ccierre_no_update BEFORE UPDATE ON cajas_cierres
    FOR EACH ROW EXECUTE FUNCTION fn_bloquear_modificacion();
CREATE TRIGGER tg_ccierre_no_delete BEFORE DELETE ON cajas_cierres
    FOR EACH ROW EXECUTE FUNCTION fn_bloquear_eliminacion();
CREATE TRIGGER tg_snapshot_no_update BEFORE UPDATE ON tickets_tarifas_snapshot
    FOR EACH ROW EXECUTE FUNCTION fn_bloquear_modificacion();
CREATE TRIGGER tg_snapshot_no_delete BEFORE DELETE ON tickets_tarifas_snapshot
    FOR EACH ROW EXECUTE FUNCTION fn_bloquear_eliminacion();

-- Pagos, tickets y cajas: se actualiza el estado (anulación/cierre), nunca se eliminan
CREATE TRIGGER tg_pagos_no_delete BEFORE DELETE ON pagos
    FOR EACH ROW EXECUTE FUNCTION fn_bloquear_eliminacion();
CREATE TRIGGER tg_tickets_no_delete BEFORE DELETE ON tickets
    FOR EACH ROW EXECUTE FUNCTION fn_bloquear_eliminacion();
CREATE TRIGGER tg_cajas_no_delete BEFORE DELETE ON cajas
    FOR EACH ROW EXECUTE FUNCTION fn_bloquear_eliminacion();
