# TODO — CYD Modulares Integrado

Estado: Draft. Ejecutar en orden; no avanzar de fase sin verificación.

## Phase 0 — Aprobación (humana)
- [x] T0.1 Revisar `docs/capability-map.md` y aprobar límites de módulos.  
  - Verify: comentario/aprobación explícita del usuario.
- [x] T0.2 Cerrar Open Questions críticas de specs (`platform-shell`, `pos-core`, `email-panel`, `ai-agent`).  
  - Verify: preguntas resueltas en specs o ADRs.

## Phase A — Platform Shell
- [x] A1 Crear estructura `backend/`, `frontend/`, `database/`, `docker/`.  
  - Verify: árbol creado, builds vacíos/configurados.
- [x] A2 Inicializar Spring Boot 3.2.x + Maven + Java 17 + paquetes por módulo.  
  - Verify: `mvn clean test`.
- [x] A3 Implementar seguridad JWT, BCrypt, `SecurityConfig`, filtro JWT.  
  - Verify: tests MockMvc 401/403/login.
- [x] A4 Implementar `ApiError` y `GlobalExceptionHandler`.  
  - Verify: tests de formato de error.
- [x] A5 Implementar módulo usuarios/auth con RBAC base.  
  - Verify: tests CRUD usuarios/admin + login activo/inactivo.
- [x] A6 Inicializar Angular shell con login, guards, interceptor, layout.  
  - Verify: `npm test`, `npm run build`.

## Phase B — POS Core
- [x] B1 Modelo de datos MySQL + entidades JPA + repositorios.  
  - Verify: `database/schema.sql` V1 con 6 tablas y claves foráneas.
- [x] B2 CRUD categorías con unicidad y restricción de eliminación.  
  - Verify: tests 409 categoría con productos.
- [x] B3 CRUD productos con autogeneración código y margen.  
  - Verify: tests código secuencial por categoría.
- [x] B4 CRUD clientes con validaciones y campos obligatorios.  
  - Verify: tests validación/creación.
- [x] B5 Ventas transaccionales: crear, calcular, afectar stock/compras.  
  - Verify: tests integración transacción completa.
- [x] B6 Editar/anular venta con reversión de impacto.  
  - Verify: tests rollback lógico/reaplicación.
- [x] B7 Generación factura PDF.  
  - Verify: test genera PDF válido con datos mínimos (OpenPDF, ADR 0014).
- [x] B8 RBAC POS completo según matriz.  
  - Verify: tests por rol/endpoints en categorías, productos, clientes y ventas.

## Phase C — Email Panel
- [x] C1 Configurar SendGrid provider y variables de entorno.  
  - Verify: `SENDGRID_API_KEY`/`SENDGRID_FROM` por env; fallo 502 si falta config.
- [x] C2 Endpoint `POST /api/emails` con validación y contrato.  
  - Verify: MockMvc 200/400/502.
- [x] C3 Persistir `EmailLog` auditoría.  
  - Verify: test persistencia éxito/fallo.
- [x] C4 Endpoints health y logs con RBAC.  
  - Verify: tests auth + respuesta.
- [x] C5 UI Angular panel de correos: form, estados, historial.  
  - Verify: tests servicio, build.

## Phase D — AI Agent
- [x] D1 Definir ADR runtime IA (Java módulo vs servicio Python).  
  - Verify: ADR 0011 aprobado (módulo Java).
- [x] D2 Implementar `LlmClient` + factory OpenAI/Anthropic.  
  - Verify: factory por `LLM_PROVIDER`; fallback local.
- [x] D3 Implementar vector store abstraction e implementación V1.  
  - Verify: `InMemoryVectorStore` index/search con similitud coseno.
- [x] D4 Ingesta de docs/fuentes del proyecto.  
  - Verify: `KnowledgeLoader` fragmenta docs y usa conocimiento integrado como fallback.
- [x] D5 Endpoint chat autenticado con RAG y citas.  
  - Verify: `POST /api/agente/chat` con `ChatResponse` y citas.
- [x] D6 UI chat agente IA en shell.  
  - Verify: build + tests servicio.
- [x] D7 Guardrails RBAC/datos permitidos/sin alucinación de citas.  
  - Verify: `DomainGuard`, contexto operativo por perfil y respuesta sin evidencia.

## Phase E — Integraciones cruzadas
- [x] E1 Enviar factura por correo desde POS.  
  - Verify: `POST /api/ventas/{id}/factura/email` adjunta PDF; test unitario del adjunto.
- [x] E2 Agente IA consulta contexto POS autorizado (read-only).  
  - Verify: `OperationalContextService` filtra datos por perfil; test de integración.
- [x] E3 Hardening: logs, rate limit básico, revisión secretos, CORS/prod.  
  - Verify: `RateLimitInterceptor` (429), auditoría de correos y consultas, secretos por env.

## Phase F — Despliegue (Cloudflare Pages + Render + SendGrid)
- [x] F1 Dockerfile multi-stage backend-only para Render (contexto raíz, puerto dinámico).  
  - Verify: `Dockerfile`, `.dockerignore`, `server.port=${PORT:8080}`.
- [x] F2 Blueprint `render.yaml` con web service Docker, PostgreSQL y variables de entorno.  
  - Verify: health check `/api/emails/health`, `DB_HOST`/`DB_PORT`/`DB_NAME` desde la base, esquema aplicado una vez.  
  - Verify: `psql "<external-connection-string>" -f database/schema.sql`.
- [x] F3 Configuración de Cloudflare Pages para la SPA Angular.  
  - Verify: `frontend/public/_redirects`, `_headers`, `wrangler.toml`, `environment.ts` apuntando a Render.
- [x] F4 Documentar arquitectura, diagrama de flujo y 5 principios clave.  
  - Verify: `docs/deployment.md`.
- [ ] F5 Crear servicios reales en Render y Cloudflare, aplicar el esquema, cargar secretos y cerrar CORS.  
  - Verify: cuentas conectadas a GitHub; `curl /api/emails/health` 200; login UI productivo.  
  - Estado 2026-12-09: Render y Pages activos (despliegue por imagen Docker, sin Git); health 200 y CORS Pages→Render verificados. Pendientes: secretos en Render (SendGrid, `RESET_LINK_BASE_URL`, proveedor LLM) y login UI productivo.
- [ ] F6 Smoke productivo E2E (login, POS, factura, correo, agente).  
  - Verify: flujos completos en `https://<proyecto>.pages.dev` con backend Render.  
  - Estado 2026-12-09: bloqueado por la contraseña del admin productivo; verificaciones sin sesión registradas en `docs/smoke-web.md`.