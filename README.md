# CYD Modulares — Base integrada del proyecto

Base documental y estructural para desarrollar el proyecto integrado: **POS + Panel de correos + Agente IA**, gobernado por Spec-Driven Development.

> Estado actual: **Fase E completada**. Base integrada funcionando: seguridad JWT con RBAC, POS transaccional con factura PDF, panel de correos con SendGrid y auditoría, agente IA con RAG, citas, guardrails, consultas web explícitas y resumen ejecutivo secuencial para administradores, envío de factura por correo y consultas operativas de solo lectura. Frontend Angular con panel, POS, correos y agente. Despliegue F1–F4 preparado; F5–F6 requieren las cuentas de Render y Cloudflare.

## Estructura

```text
cydmodulares/
├── README.md
├── constitucion.md                  # Fuente: reglas rectoras POS
├── agente.md                        # Fuente: app envío de correo
├── DOCUMENTACION_UNIFICADA.md       # Consolidado histórico
├── backend/                         # Spring Boot 3.2 · Java 17 · Maven
│   └── src/main/java/com/cydmodulares/platform/
│       ├── auth/                    # login JWT
│       ├── users/                   # CRUD de usuarios (admin)
│       ├── pos/                     # categorías, productos, clientes, ventas, factura
│       ├── email/                   # panel de correos (SendGrid, sanitización, auditoría)
│       ├── ai/                      # agente: RAG, LLM, guardrails, auditoría de consultas
│       └── shared/                  # seguridad, errores, configuración
├── frontend/                        # Angular 20 · standalone components
│   └── src/app/
│       ├── core/                    # auth, interceptor, guards, servicios API
│       ├── layout/                  # shell con navegación por rol
│       └── features/                # login, panel, usuarios, módulos futuros
├── database/                        # esquema PostgreSQL
├── docker/                          # compose local
├── docs/
│   ├── capability-map.md            # Phase 0: mapa de capacidades y dependencias
│   ├── deployment.md                # flujo Cloudflare Pages → Render → SendGrid
│   └── adr/                         # decisiones de arquitectura
├── render.yaml                      # blueprint Render (Docker + PostgreSQL)
├── Dockerfile                       # imagen backend-only para Render
├── spec/                            # Specs por capacidad (fuente de verdad por módulo)
│   ├── SPEC-platform-shell.md
│   ├── SPEC-pos-core.md
│   ├── SPEC-email-panel.md
│   └── SPEC-ai-agent.md
├── tasks/
│   ├── plan.md                      # Plan técnico
│   └── todo.md                      # Tareas verificables
└── llm-integration/                 # Spec inicial previa (referencia histórica)
    ├── spec.md
    ├── plan.md
    └── tasks.md
```

## Estado de implementación

| Fase | Alcance | Estado |
|---|---|---|
| A — Platform shell | Auth JWT, RBAC, errores homogéneos, usuarios, login y shell Angular | Implementado |
| B — POS core | Categorías, productos, clientes, ventas, factura | Implementado |
| C — Email panel | Envío, historial, configuración | Implementado |
| D — Agente IA | RAG, chat con citas, guardrails | Implementado |
| E — Integraciones | Factura por correo, consultas POS del agente, hardening | Implementado |

Comandos de verificación:

```bash
cd backend && mvn test                 # tests + reporte JaCoCo en target/site/jacoco
cd frontend && npm run build           # build de producción
cd frontend && npx ng test --watch=false --browsers=ChromeHeadless
```

## Despliegue

Arquitectura productiva: **Navegador → Cloudflare Pages (Angular) → Render (Docker, Spring Boot) → SendGrid**, con PostgreSQL gestionado en Render. Guía completa, diagrama y los 5 principios clave: [docs/deployment.md](docs/deployment.md).

| Capa | Plataforma | Artefacto |
|---|---|---|
| Frontend | Cloudflare Pages | `frontend/public/_redirects`, `_headers`, `wrangler.toml` |
| Backend | Render Web Service (Docker) | `Dockerfile`, `render.yaml` |
| Base de datos | Render PostgreSQL | `database/schema.sql` aplicado una vez con `psql` |
| Correo | SendGrid API v3 | `SENDGRID_API_KEY` y `SENDGRID_FROM` en Render |

Variables de entorno relevantes:

| Variable | Uso | Default |
|---|---|---|
| `DB_URL` (o `DB_HOST`, `DB_PORT`, `DB_NAME`), `DB_USER`, `DB_PASSWORD` | PostgreSQL | local |
| `PORT` | Puerto HTTP (Render lo inyecta) | `8080` |
| `JWT_SECRET` | Firma HS256 (≥32 bytes UTF-8) | requerido en producción |
| `CORS_ALLOWED_ORIGINS` | Orígenes permitidos (lista blanca) | `http://localhost:4200` |
| `POS_IMPUESTO_PORCENTAJE` | Tasa de impuesto POS | `19` |
| `SENDGRID_API_KEY`, `SENDGRID_FROM`, `SENDGRID_FROM_NAME` | Envío de correos y enlaces de recuperación | sin configurar |
| `RESET_LINK_BASE_URL` | Base del enlace de recuperación de contraseña | `http://localhost:4200` |
| `RESET_TOKEN_TTL_MINUTES`, `RESET_RATE_VENTANA_MINUTOS` | Vigencia del token y ventana de límites | `30` / `15` min |
| `RESET_RATE_MAX_POR_CUENTA`, `RESET_RATE_MAX_POR_IP` | Solicitudes de recuperación por cuenta e IP | `3` / `10` |
| `LLM_PROVIDER` | `local`, `gemini`, `openai` o `anthropic` | `local` (RAG extractivo) |
| `LLM_API_KEY`, `LLM_MODEL`, `LLM_BASE_URL` | Proveedor LLM | vacío |
| `WEB_SEARCH_ENABLED`, `WEB_SEARCH_PROVIDER` | Consulta web explícita del agente (`wikipedia` o `tavily`) | `true` / `wikipedia` |
| `WEB_SEARCH_API_KEY` | API key de Tavily (opcional) | vacío |
| `WEB_SEARCH_MAX_RESULTADOS`, `WEB_SEARCH_TIMEOUT_SECONDS` | Resultados y timeout HTTP de la búsqueda web | `4` / `6` s |
| `AI_DOCS_PATHS` | Rutas indexadas por el RAG | `README.md`, `docs`, `spec`, etc. |
| `RATE_LIMIT_MAX`, `RATE_LIMIT_WINDOW` | Límite de solicitudes por usuario | `20` / `60` s |
| `APP_BOOTSTRAP_ADMIN_ENABLED`, `APP_BOOTSTRAP_ADMIN_PASSWORD`, `APP_BOOTSTRAP_ADMIN_EMAIL` | Administrador inicial (solo primer arranque) | deshabilitado |

## Flujo Spec-Driven

1. **Phase 0 — Capability map**: revisar `docs/capability-map.md`.
2. **Phase 1 — Specify**: revisar/aprobar specs en `spec/`.
3. **Phase 2 — Plan**: revisar `tasks/plan.md`.
4. **Phase 3 — Tasks**: ejecutar `tasks/todo.md`.
5. **Phase 4 — Implement**: implementar por tareas, con verificación.

## Decisiones base

- **Un solo proyecto integrado**: misma base, módulos con límites claros.
- **Dominio POS** manda en reglas de negocio (`constitucion.md`).
- **Email** se integra como panel/módulo (`agente.md`).
- **Agente IA** se integra para asistir sobre información y funcionamiento del proyecto (no trámites migratorios).
- No iniciar implementación sin aprobación humana de specs/plan.