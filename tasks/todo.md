# TODO — CYD Modulares Integrado

Estado: Draft. Ejecutar en orden; no avanzar de fase sin verificación.

## Phase 0 — Aprobación (humana)
- [ ] T0.1 Revisar `docs/capability-map.md` y aprobar límites de módulos.  
  - Verify: comentario/aprobación explícita del usuario.
- [ ] T0.2 Cerrar Open Questions críticas de specs (`platform-shell`, `pos-core`, `email-panel`, `ai-agent`).  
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
- [ ] C1 Configurar SendGrid provider y variables de entorno.  
  - Verify: arranque sin secretos en código; fail claro si falta config.
- [ ] C2 Endpoint `POST /api/emails` con validación y contrato.  
  - Verify: MockMvc 200/400/502.
- [ ] C3 Persistir `EmailLog` auditoría.  
  - Verify: test persistencia éxito/fallo.
- [ ] C4 Endpoints health y logs con RBAC.  
  - Verify: tests auth + respuesta.
- [ ] C5 UI Angular panel de correos: form, estados, historial.  
  - Verify: tests componentes/servicio, build.

## Phase D — AI Agent
- [ ] D1 Definir ADR runtime IA (Java módulo vs servicio Python).  
  - Verify: ADR aprobado.
- [ ] D2 Implementar `LlmClient` + factory OpenAI/Anthropic.  
  - Verify: unit tests con mocks.
- [ ] D3 Implementar vector store abstraction e implementación V1.  
  - Verify: unit tests index/search.
- [ ] D4 Ingesta de docs/fuentes del proyecto.  
  - Verify: test ingesta genera chunks/citas.
- [ ] D5 Endpoint chat autenticado con RAG y citas.  
  - Verify: integration/E2E con respuesta citada.
- [ ] D6 UI chat agente IA en shell.  
  - Verify: build + test componente.
- [ ] D7 Guardrails RBAC/datos permitidos/sin alucinación de citas.  
  - Verify: tests de seguridad/contenido.

## Phase E — Integraciones cruzadas
- [ ] E1 Enviar factura por correo desde POS.  
  - Verify: E2E venta -> generar factura -> enviar email.
- [ ] E2 Agente IA consulta contexto POS autorizado (read-only).  
  - Verify: E2E pregunta con respuesta basada en datos permitidos.
- [ ] E3 Hardening: logs, rate limit básico, revisión secretos, CORS/prod.  
  - Verify: checklist seguridad + tests.