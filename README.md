# CYD Modulares — Base integrada del proyecto

Base documental y estructural para desarrollar el proyecto integrado: **POS + Panel de correos + Agente IA**, gobernado por Spec-Driven Development.

> Estado actual: **Fase E completada**. Base integrada funcionando: seguridad JWT con RBAC, POS transaccional con factura PDF, panel de correos con SendGrid y auditoría, agente IA con RAG, citas y guardrails, envío de factura por correo y consultas operativas de solo lectura. Frontend Angular con panel, POS, correos y agente.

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
├── database/                        # esquema MySQL
├── docker/                          # compose local
├── docs/
│   ├── capability-map.md            # Phase 0: mapa de capacidades y dependencias
│   └── adr/                         # decisiones de arquitectura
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

Variables de entorno relevantes:

| Variable | Uso | Default |
|---|---|---|
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | MySQL | local |
| `JWT_SECRET` | Firma HS256 (≥32 bytes UTF-8) | requerido en producción |
| `POS_IMPUESTO_PORCENTAJE` | Tasa de impuesto POS | `19` |
| `SENDGRID_API_KEY`, `SENDGRID_FROM`, `SENDGRID_FROM_NAME` | Envío de correos | sin configurar |
| `LLM_PROVIDER` | `local`, `openai` o `anthropic` | `local` (RAG extractivo) |
| `LLM_API_KEY`, `LLM_MODEL`, `LLM_BASE_URL` | Proveedor LLM | vacío |
| `AI_DOCS_PATHS` | Rutas indexadas por el RAG | `README.md`, `docs`, `spec`, etc. |
| `RATE_LIMIT_MAX`, `RATE_LIMIT_WINDOW` | Límite de solicitudes por usuario | `20` / `60` s |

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