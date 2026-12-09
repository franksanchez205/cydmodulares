package com.cydmodulares.platform.ai.rag;

import java.util.List;

public final class BuiltInKnowledge {

        private BuiltInKnowledge() {
        }

        public static List<DocumentChunk> chunks() {
                return List.of(
                                new DocumentChunk("Conocimiento integrado", "Propósito del proyecto",
                                                """
                                                                CYD Modulares es una plataforma integrada para un taller de muebles modulares.
                                                                Reúne en una sola base el punto de venta (POS), el panel de correos y el agente
                                                                de IA. El backend es Spring Boot 3.2 con Java 17; el frontend es Angular 20 con
                                                                componentes standalone. La base de datos es MySQL 8 con InnoDB y utf8mb4. La
                                                                seguridad usa JWT HS256 sin estado y BCrypt para contraseñas.
                                                                """),
                                new DocumentChunk("Conocimiento integrado", "Roles y permisos (RBAC)",
                                                """
                                                                Perfiles: ADMINISTRADOR, ESPECIAL y VENDEDOR. El administrador gestiona todo:
                                                                usuarios, categorías, productos, clientes, ventas, factura, correos y agente.
                                                                El especial opera el catálogo (categorías y productos), envía correos y usa el
                                                                agente; no puede listar clientes ni ventas, ni anular ventas. El vendedor usa el
                                                                POS de forma limitada: crea y consulta ventas, descarga facturas, gestiona
                                                                clientes sin eliminarlos, consulta productos y usa el agente con datos
                                                                permitidos. El vendedor no puede crear ni editar productos o categorías, no
                                                                elimina clientes y no accede al panel de correos.
                                                                """),
                                new DocumentChunk("Conocimiento integrado", "Reglas del POS",
                                                """
                                                                Categorías: nombre obligatorio y único; no se pueden eliminar si tienen
                                                                productos. Productos: requieren categoría, código único autogenerado como
                                                                identificador de categoría más consecutivo (por ejemplo 101, 102), stock y
                                                                precios no negativos, margen por defecto del 40 por ciento. Clientes: nombre,
                                                                documento único, correo, teléfono, dirección y fecha de nacimiento obligatorios;
                                                                la baja lógica o eliminación la controla el administrador.
                                                                """),
                                new DocumentChunk("Conocimiento integrado", "Ventas y facturación",
                                                """
                                                                La primera venta usa el código 10001 y luego incrementa. Una venta requiere
                                                                cliente existente y vendedor autenticado, descuenta stock, suma unidades vendidas
                                                                al producto y actualiza compras y última compra del cliente en una sola
                                                                transacción. Rechaza stock insuficiente sin efectos parciales. El neto es la suma
                                                                de precio unitario por cantidad; el impuesto se calcula con la tasa configurada
                                                                (19 por ciento por defecto) y el total es neto más impuesto. Editar una venta
                                                                revierte el impacto anterior y aplica el nuevo. Anular revierte stock y compras,
                                                                deja la venta en estado ANULADA y no permite reutilizar su código. La factura es
                                                                un PDF interno generado con OpenPDF; no es facturación electrónica DIAN.
                                                                """),
                                new DocumentChunk("Conocimiento integrado", "Panel de correos",
                                                """
                                                                El panel de correos permite enviar mensajes por SendGrid desde cuentas
                                                                autorizadas. El contrato es POST /api/emails con destinatario, nombre, asunto y
                                                                mensaje. El mensaje acepta texto plano o HTML básico y se sanea en el servidor con
                                                                una allowlist: párrafos, negrita, énfasis, listas, encabezados y enlaces. Cada
                                                                intento se registra en email_logs con estado ENVIADO o FALLIDO, identificador del
                                                                proveedor, error y usuario. GET /api/emails/logs devuelve los últimos cien
                                                                registros para administrador y especial. GET /api/emails/health responde
                                                                {"status":"ok"}. Si SendGrid no está configurado o rechaza el envío, la API
                                                                responde 502 sin exponer secretos.
                                                                """),
                                new DocumentChunk("Conocimiento integrado", "Agente de IA",
                                                """
                                                                El agente de IA responde únicamente sobre el proyecto CYD Modulares: POS, panel
                                                                de correos, RBAC, arquitectura, documentación y datos operativos autorizados. No
                                                                responde sobre trámites migratorios ni temas ajenos al proyecto. Cuando usa
                                                                documentación indexada debe incluir citas de las fuentes. Si no hay evidencia
                                                                suficiente, lo declara y no inventa fuentes. El agente es de solo lectura: no crea
                                                                ventas, no envía correos y no ejecuta acciones destructivas. Las consultas quedan
                                                                auditadas con usuario, proveedor, uso de fuentes y fecha.
                                                                """),
                                new DocumentChunk("Conocimiento integrado", "Arquitectura y despliegue",
                                                """
                                                                El repositorio separa backend y frontend. El backend expone /api y valida JWT en
                                                                cada solicitud; los errores usan el formato ApiError con timestamp, status, error,
                                                                message y path. El frontend usa rutas lazy, guards por rol e interceptor que
                                                                agrega el token. En desarrollo el frontend corre en localhost:4200 y consume
                                                                http://localhost:8080/api con CORS habilitado. En producción se sirve el bundle
                                                                Angular desde el mismo host. Las variables sensibles se pasan por entorno:
                                                                DB_URL, DB_USER, DB_PASSWORD, JWT_SECRET, POS_IMPUESTO_PORCENTAJE,
                                                                SENDGRID_API_KEY, SENDGRID_FROM, LLM_API_KEY y LLM_PROVIDER.
                                                                """),
                                new DocumentChunk("Conocimiento integrado", "Límites del asistente",
                                                """
                                                                El asistente no debe inventar datos de ventas, clientes o correos. Ante una pregunta fuera de
                                                                alcance, debe explicar que solo puede ayudar con la operación y documentación de
                                                                CYD Modulares.
                                                                """));
        }
}
