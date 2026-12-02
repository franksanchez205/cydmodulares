# Plan Técnico — CYD Modulares Integrado

**Estado:** Draft (Phase 2) — no implementar antes de aprobación humana de specs.  
**Basado en:** `docs/capability-map.md`, `spec/SPEC-*.md`.

## 1. Objetivo

Entregar una base integrada con shell de plataforma, POS core, panel de correos y agente IA del proyecto, en ciclos pequeños y verificables.

## 2. Decisiones técnicas a cerrar antes de código

| Decisión | Opciones | Impacto | Recomendación inicial |
|---|---|---|---|
| Estrategia frontend en prod | Embebido en Spring Boot / separado | CORS, deploy, DX | **Decidido: separados** (ADR 0002) |
| Esquema ventas | JSON actual / `detalle_ventas` normalizado | integridad, reportes | Normalizar en V1 si costo controlado |
| Librería PDF | OpenPDF/otra | licencias, implementación | ADR antes de implementar |
| IA runtime | Java dentro backend / servicio Python | complejidad, velocidad | Java módulo simple o Python aislado por ADR; no mezclar sin contrato |
| Vector store V1 | in-memory / pgvector / Chroma | persistencia, ops | in-memory + interfaz; pgvector si ya hay Postgres no aplica (MySQL) -> evaluar Chroma/pgvector separado |
| HTML de correo | sanitizado/plantillas / raw | seguridad XSS | sanitizar o plantillas seguras |

## 3. Fases de implementación

### Fase A — Fundaciones (platform-shell)
- Estructura repo `backend/`, `frontend/`, `database/`, `docker/`.
- Configuración Spring Boot, MySQL, env vars, perfiles dev/test.
- Seguridad JWT, BCrypt, RBAC, `ApiError`.
- Auth login/me, usuarios admin.
- Shell Angular: login, layout, guards, interceptor JWT.
- **Verificación:** `mvn test`, `npm test`, login + ruta protegida.

### Fase B — POS Core
- Entidades/repos/DTOs/servicios/controladores: categorías, productos, clientes.
- Reglas de negocio: códigos únicos, margen, validaciones.
- Ventas transaccionales: crear/editar/anular, stock, compras cliente.
- Factura PDF.
- **Verificación:** tests unitarios/integración de ventas, RBAC por rol, PDF generado.

### Fase C — Email Panel
- Config SendGrid, servicio proveedor, auditoría `EmailLog`.
- Endpoint enviar, health, logs.
- UI panel: formulario reactivo, historial, estados.
- **Verificación:** MockMvc contrato, tests frontend, smoke health.

### Fase D — AI Agent
- Interfaz `LlmClient` + proveedores OpenAI/Anthropic.
- Ingesta de docs del proyecto y fuentes permitidas.
- Vector store abstraction + implementación V1.
- Endpoint chat autenticado con citas.
- UI chat en shell.
- **Verificación:** unit mocks, integración con key, E2E con citas, control RBAC.

### Fase E — Integraciones cruzadas y hardening
- Enviar factura por correo desde POS (usa email-panel).
- Agente consulta contexto POS permitido (read-only).
- Observabilidad, auditoría, rate limiting básico, hardening seguridad.
- **Verificación:** E2E flujos cruzados, revisión seguridad, pruebas de regresión.

## 4. Riesgos y mitigación

| Riesgo | Mitigación |
|---|---|
| Mezcla de dominios en agente IA | Scope estricto en spec: solo proyecto; pruebas de prompt/RAG. |
| Inconsistencia transaccional en ventas | `@Transactional`, tests de rollback/efectos parciales. |
| Fuga de secretos | env vars, no logs, revisión pre-commit. |
| Acoplamiento entre módulos | paquetes por módulo, interfaces internas, revisión de dependencias. |
| HTML/email injection | sanitización/plantillas, validación, escaping en UI. |
| IA expone datos no autorizados | filtrar por RBAC antes de retrieval/respuesta. |

## 5. Estrategia de verificación

- Por tarea: test o comando verificable.
- Por fase: suite del módulo + smoke E2E.
- Antes de merge: `mvn test`, tests frontend, lint/format, revisión de seguridad básica.
- Criterio de salida V1: success criteria de specs aprobadas en verde.