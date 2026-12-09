-- CYD Modulares - esquema V1 (PostgreSQL)
-- Fuente de reglas: constitucion.md + ADRs 0004/0005/0006/0012/0013

CREATE TABLE IF NOT EXISTS usuarios (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre          VARCHAR(120) NOT NULL,
    usuario         VARCHAR(30)  NOT NULL UNIQUE,
    email           VARCHAR(150),
    password        VARCHAR(100) NOT NULL,
    perfil          VARCHAR(20)  NOT NULL,
    foto            VARCHAR(255),
    estado          INT          NOT NULL DEFAULT 1,
    ultimo_login    TIMESTAMP,
    fecha_creacion  TIMESTAMP    NOT NULL,
    CONSTRAINT ck_usuarios_estado CHECK (estado IN (0, 1)),
    CONSTRAINT ck_usuarios_perfil CHECK (perfil IN ('ADMINISTRADOR', 'ESPECIAL', 'VENDEDOR'))
);

ALTER TABLE usuarios ADD COLUMN IF NOT EXISTS email VARCHAR(150);
CREATE UNIQUE INDEX IF NOT EXISTS ux_usuarios_email
    ON usuarios (LOWER(email))
    WHERE email IS NOT NULL;

CREATE TABLE IF NOT EXISTS password_reset_tokens (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id    BIGINT      NOT NULL REFERENCES usuarios (id) ON DELETE CASCADE,
    token_hash    VARCHAR(64) NOT NULL UNIQUE,
    creado_en     TIMESTAMP   NOT NULL,
    expira_en     TIMESTAMP   NOT NULL,
    usado_en      TIMESTAMP,
    solicitado_ip VARCHAR(45)
);
CREATE INDEX IF NOT EXISTS ix_reset_tokens_usuario
    ON password_reset_tokens (usuario_id, usado_en);

CREATE TABLE IF NOT EXISTS categorias (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre          VARCHAR(100) NOT NULL UNIQUE,
    fecha_creacion  TIMESTAMP    NOT NULL
);

CREATE TABLE IF NOT EXISTS productos (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_categoria    BIGINT        NOT NULL REFERENCES categorias(id),
    codigo          VARCHAR(40)   NOT NULL UNIQUE,
    descripcion     VARCHAR(255)  NOT NULL,
    imagen          VARCHAR(255),
    stock           INT           NOT NULL DEFAULT 0,
    precio_compra   NUMERIC(14,2) NOT NULL,
    precio_venta    NUMERIC(14,2) NOT NULL,
    ventas          INT           NOT NULL DEFAULT 0,
    fecha_creacion  TIMESTAMP     NOT NULL,
    CONSTRAINT ck_productos_stock CHECK (stock >= 0),
    CONSTRAINT ck_productos_ventas CHECK (ventas >= 0),
    CONSTRAINT ck_productos_precio_compra CHECK (precio_compra >= 0),
    CONSTRAINT ck_productos_precio_venta CHECK (precio_venta >= 0)
);
CREATE INDEX IF NOT EXISTS ix_productos_categoria ON productos(id_categoria);

CREATE TABLE IF NOT EXISTS clientes (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre           VARCHAR(120) NOT NULL,
    documento        VARCHAR(40)  NOT NULL UNIQUE,
    email            VARCHAR(150) NOT NULL,
    telefono         VARCHAR(30)  NOT NULL,
    direccion        VARCHAR(255) NOT NULL,
    fecha_nacimiento DATE         NOT NULL,
    compras          INT          NOT NULL DEFAULT 0,
    ultima_compra    TIMESTAMP,
    fecha_creacion   TIMESTAMP    NOT NULL,
    CONSTRAINT ck_clientes_compras CHECK (compras >= 0)
);
CREATE INDEX IF NOT EXISTS ix_clientes_email ON clientes(email);

CREATE TABLE IF NOT EXISTS ventas (
    id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    codigo               BIGINT        NOT NULL UNIQUE,
    id_cliente           BIGINT        NOT NULL REFERENCES clientes(id),
    id_vendedor          BIGINT        NOT NULL REFERENCES usuarios(id),
    porcentaje_impuesto  NUMERIC(5,2)  NOT NULL,
    impuesto             NUMERIC(14,2) NOT NULL,
    neto                 NUMERIC(14,2) NOT NULL,
    total                NUMERIC(14,2) NOT NULL,
    metodo_pago          VARCHAR(40)   NOT NULL,
    estado               VARCHAR(20)   NOT NULL DEFAULT 'CONFIRMADA',
    fecha                TIMESTAMP     NOT NULL,
    CONSTRAINT ck_ventas_estado CHECK (estado IN ('CONFIRMADA', 'ANULADA')),
    CONSTRAINT ck_ventas_totales CHECK (neto >= 0 AND impuesto >= 0 AND total >= 0)
);
CREATE INDEX IF NOT EXISTS ix_ventas_cliente ON ventas(id_cliente);
CREATE INDEX IF NOT EXISTS ix_ventas_vendedor ON ventas(id_vendedor);
CREATE INDEX IF NOT EXISTS ix_ventas_fecha ON ventas(fecha);

CREATE TABLE IF NOT EXISTS detalle_ventas (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_venta         BIGINT        NOT NULL REFERENCES ventas(id) ON DELETE CASCADE,
    id_producto      BIGINT        NOT NULL REFERENCES productos(id),
    cantidad         INT           NOT NULL,
    precio_unitario  NUMERIC(14,2) NOT NULL,
    subtotal         NUMERIC(14,2) NOT NULL,
    CONSTRAINT ck_detalle_cantidad CHECK (cantidad > 0),
    CONSTRAINT ck_detalle_subtotal CHECK (subtotal >= 0)
);
CREATE INDEX IF NOT EXISTS ix_detalle_venta ON detalle_ventas(id_venta);
CREATE INDEX IF NOT EXISTS ix_detalle_producto ON detalle_ventas(id_producto);

CREATE TABLE IF NOT EXISTS email_logs (
    id                    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    destinatario          VARCHAR(150) NOT NULL,
    nombre_destinatario   VARCHAR(150) NOT NULL,
    asunto                VARCHAR(200) NOT NULL,
    estado                VARCHAR(20)  NOT NULL,
    proveedor_id          VARCHAR(100),
    error                 VARCHAR(500),
    creado_por            VARCHAR(30)  NOT NULL,
    fecha_creacion        TIMESTAMP    NOT NULL,
    CONSTRAINT ck_email_logs_estado CHECK (estado IN ('ENVIADO', 'FALLIDO'))
);
CREATE INDEX IF NOT EXISTS ix_email_logs_fecha ON email_logs(fecha_creacion);
CREATE INDEX IF NOT EXISTS ix_email_logs_estado ON email_logs(estado);

CREATE TABLE IF NOT EXISTS ai_query_logs (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    pregunta        VARCHAR(1000) NOT NULL,
    respuesta       VARCHAR(4000) NOT NULL,
    proveedor       VARCHAR(40)   NOT NULL,
    con_citas       BOOLEAN       NOT NULL,
    citas           INT           NOT NULL,
    perfil          VARCHAR(20)   NOT NULL,
    usuario         VARCHAR(30)   NOT NULL,
    fecha_creacion  TIMESTAMP     NOT NULL
);
CREATE INDEX IF NOT EXISTS ix_ai_query_logs_fecha ON ai_query_logs(fecha_creacion);
CREATE INDEX IF NOT EXISTS ix_ai_query_logs_usuario ON ai_query_logs(usuario);
