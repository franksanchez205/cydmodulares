-- CYD Modulares — esquema V1
-- Fuente de reglas: constitucion.md · ADR 0004 (impuesto), 0005 (detalle_ventas),
-- 0006 (factura interna), 0012 (baja lógica de usuarios), 0013 (estado de venta).
-- MySQL 8 · InnoDB · utf8mb4

CREATE DATABASE IF NOT EXISTS proyectos3 CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE proyectos3;

CREATE TABLE IF NOT EXISTS usuarios (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    nombre          VARCHAR(120) NOT NULL,
    usuario         VARCHAR(30)  NOT NULL,
    password        VARCHAR(100) NOT NULL,
    perfil          VARCHAR(20)  NOT NULL,
    foto            VARCHAR(255) NULL,
    estado          INT          NOT NULL DEFAULT 1,
    ultimo_login    DATETIME     NULL,
    fecha_creacion  DATETIME     NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_usuarios_usuario (usuario),
    CONSTRAINT ck_usuarios_estado CHECK (estado IN (0, 1)),
    CONSTRAINT ck_usuarios_perfil CHECK (perfil IN ('ADMINISTRADOR', 'ESPECIAL', 'VENDEDOR'))
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS categorias (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    nombre          VARCHAR(100) NOT NULL,
    fecha_creacion  DATETIME     NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_categorias_nombre (nombre)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS productos (
    id              BIGINT        NOT NULL AUTO_INCREMENT,
    id_categoria    BIGINT        NOT NULL,
    codigo          VARCHAR(40)   NOT NULL,
    descripcion     VARCHAR(255)  NOT NULL,
    imagen          VARCHAR(255)  NULL,
    stock           INT           NOT NULL DEFAULT 0,
    precio_compra   DECIMAL(14, 2) NOT NULL,
    precio_venta    DECIMAL(14, 2) NOT NULL,
    ventas          INT           NOT NULL DEFAULT 0,
    fecha_creacion  DATETIME      NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_productos_codigo (codigo),
    KEY ix_productos_categoria (id_categoria),
    CONSTRAINT fk_productos_categoria FOREIGN KEY (id_categoria) REFERENCES categorias (id),
    CONSTRAINT ck_productos_stock CHECK (stock >= 0),
    CONSTRAINT ck_productos_ventas CHECK (ventas >= 0),
    CONSTRAINT ck_productos_precio_compra CHECK (precio_compra >= 0),
    CONSTRAINT ck_productos_precio_venta CHECK (precio_venta >= 0)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS clientes (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    nombre           VARCHAR(120) NOT NULL,
    documento        VARCHAR(40)  NOT NULL,
    email            VARCHAR(150) NOT NULL,
    telefono         VARCHAR(30)  NOT NULL,
    direccion        VARCHAR(255) NOT NULL,
    fecha_nacimiento DATE         NOT NULL,
    compras          INT          NOT NULL DEFAULT 0,
    ultima_compra    DATETIME     NULL,
    fecha_creacion   DATETIME     NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_clientes_documento (documento),
    KEY ix_clientes_email (email),
    CONSTRAINT ck_clientes_compras CHECK (compras >= 0)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS ventas (
    id                   BIGINT        NOT NULL AUTO_INCREMENT,
    codigo               BIGINT        NOT NULL,
    id_cliente           BIGINT        NOT NULL,
    id_vendedor          BIGINT        NOT NULL,
    porcentaje_impuesto  DECIMAL(5, 2) NOT NULL,
    impuesto             DECIMAL(14, 2) NOT NULL,
    neto                 DECIMAL(14, 2) NOT NULL,
    total                DECIMAL(14, 2) NOT NULL,
    metodo_pago          VARCHAR(40)   NOT NULL,
    estado               VARCHAR(20)   NOT NULL DEFAULT 'CONFIRMADA',
    fecha                DATETIME      NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_ventas_codigo (codigo),
    KEY ix_ventas_cliente (id_cliente),
    KEY ix_ventas_vendedor (id_vendedor),
    KEY ix_ventas_fecha (fecha),
    CONSTRAINT fk_ventas_cliente FOREIGN KEY (id_cliente) REFERENCES clientes (id),
    CONSTRAINT fk_ventas_vendedor FOREIGN KEY (id_vendedor) REFERENCES usuarios (id),
    CONSTRAINT ck_ventas_estado CHECK (estado IN ('CONFIRMADA', 'ANULADA')),
    CONSTRAINT ck_ventas_totales CHECK (neto >= 0 AND impuesto >= 0 AND total >= 0)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS detalle_ventas (
    id               BIGINT        NOT NULL AUTO_INCREMENT,
    id_venta         BIGINT        NOT NULL,
    id_producto      BIGINT        NOT NULL,
    cantidad         INT           NOT NULL,
    precio_unitario  DECIMAL(14, 2) NOT NULL,
    subtotal         DECIMAL(14, 2) NOT NULL,
    PRIMARY KEY (id),
    KEY ix_detalle_venta (id_venta),
    KEY ix_detalle_producto (id_producto),
    CONSTRAINT fk_detalle_venta FOREIGN KEY (id_venta) REFERENCES ventas (id) ON DELETE CASCADE,
    CONSTRAINT fk_detalle_producto FOREIGN KEY (id_producto) REFERENCES productos (id),
    CONSTRAINT ck_detalle_cantidad CHECK (cantidad > 0),
    CONSTRAINT ck_detalle_subtotal CHECK (subtotal >= 0)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS email_logs (
    id                    BIGINT       NOT NULL AUTO_INCREMENT,
    destinatario          VARCHAR(150) NOT NULL,
    nombre_destinatario   VARCHAR(150) NOT NULL,
    asunto                VARCHAR(200) NOT NULL,
    estado                VARCHAR(20)  NOT NULL,
    proveedor_id          VARCHAR(100) NULL,
    error                 VARCHAR(500) NULL,
    creado_por            VARCHAR(30)  NOT NULL,
    fecha_creacion        DATETIME     NOT NULL,
    PRIMARY KEY (id),
    KEY ix_email_logs_fecha (fecha_creacion),
    KEY ix_email_logs_estado (estado),
    CONSTRAINT ck_email_logs_estado CHECK (estado IN ('ENVIADO', 'FALLIDO'))
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS ai_query_logs (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    pregunta        VARCHAR(1000) NOT NULL,
    respuesta       VARCHAR(4000) NOT NULL,
    proveedor       VARCHAR(40)  NOT NULL,
    con_citas       BOOLEAN      NOT NULL,
    citas           INT          NOT NULL,
    perfil          VARCHAR(20)  NOT NULL,
    usuario         VARCHAR(30)  NOT NULL,
    fecha_creacion  DATETIME     NOT NULL,
    PRIMARY KEY (id),
    KEY ix_ai_query_logs_fecha (fecha_creacion),
    KEY ix_ai_query_logs_usuario (usuario)
) ENGINE = InnoDB;
