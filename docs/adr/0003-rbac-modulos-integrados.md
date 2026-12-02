# ADR 0003 — RBAC para módulos integrados

- **Estado:** Aceptado (propuesta de Phase 0, confirmada para avanzar)
- **Fecha:** 2026-12-02
- **Decisores:** Usuario (confirmación "continua" sobre matriz propuesta)

## Contexto

`constitucion.md` define RBAC para POS. La plataforma integrada agrega `email-panel` y `ai-agent`; se requiere matriz unificada.

## Decisión

Adoptar la matriz RBAC unificada:

| Recurso | Administrador | Especial | Vendedor |
|---|---|---|---|
| `POST /api/auth/login` | Público | Público | Público |
| `/api/usuarios/**` | CRUD + activar/desactivar | Denegado | Denegado |
| `/api/categorias/**` | CRUD | Crear/Leer/Editar (sin eliminar) | Solo lectura |
| `/api/productos/**` | CRUD | CRUD | Solo lectura |
| `/api/clientes/**` | CRUD | Denegado | Crear/Leer/Editar (sin eliminar) |
| `/api/ventas/**` | CRUD + factura | Denegado | Crear/Leer + factura |
| `/api/reportes/**` | Completo + exportación | Denegado | Denegado |
| `/api/emails/**` | Enviar + historial + config | Enviar + historial | Denegado |
| `/api/ai/chat/**` | Usar + config/auditoría | Usar | Usar (solo datos permitidos por su RBAC) |

## Consecuencias

- Mantiene compatibilidad con reglas POS existentes.
- El agente IA no es una vía de escalamiento de privilegios: filtra por RBAC del usuario autenticado.
- El panel de correo queda restringido a roles operativos/administrativos.

## Reglas

- Autorización siempre en backend (`@PreAuthorize`/HttpSecurity).
- IA aplica RBAC antes de retrieval y antes de responder con datos.
- Cualquier cambio de matriz requiere nuevo ADR.