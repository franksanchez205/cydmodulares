# Capability Map — CYD Modulares Integrado

**Estado:** Propuesto (Phase 0) — requiere revisión humana antes de escribir/ajustar specs por módulo.

## Objetivo

Integrar en una misma base de proyecto: **POS CYD Modulares + Panel de correos + Agente IA del proyecto**.

## Supuestos a validar

1. El producto principal es CYD Modulares; POS es el dominio de negocio central.
2. El agente IA asiste sobre el proyecto (POS, correos, operación, documentación), no sobre trámites migratorios.
3. Se busca una base integrada (monorepo/monolito modular), no tres sistemas desplegados sin relación.
4. Stack objetivo: Java 17 + Spring Boot 3.2.x + Maven + MySQL + JWT para backend; Angular para frontend; SendGrid para correo; proveedor LLM configurable (OpenAI/Anthropic) para IA.
5. No hay código existente en este workspace; esta estructura es la base para iniciar desarrollo.
6. Frontend y backend se despliegan separados; CORS controlado por entorno (ADR 0002).

> Corregir estos supuestos antes de aprobar el mapa.

## Mapa de capacidades

| Module ID | Responsabilidad | Depende de | Fuente documental | Salida esperada |
|---|---|---:|---|---|
| `platform-shell` | Auth JWT, RBAC, usuarios/sesión, layout, navegación, configuración, auditoría base, convenciones API/errores | — | `constitucion.md` | Base común backend/frontend |
| `pos-core` | Categorías, productos, clientes, ventas transaccionales, stock, factura PDF | `platform-shell` | `constitucion.md` | Módulo POS operativo |
| `email-panel` | Panel UI de envío, historial/auditoría, estado, plantillas, integración SendGrid | `platform-shell` | `agente.md` | Módulo de correos integrado |
| `ai-agent` | Chat/agente IA, proveedor LLM configurable, RAG sobre docs/datos permitidos del proyecto, citas de fuentes | `platform-shell`, `pos-core` (lectura), `email-panel` (opcional) | `llm-integration/*` adaptado | Asistente IA integrado |

## Dependencias

```text
platform-shell
├── pos-core
│   └── ai-agent (consulta contexto POS permitido)
├── email-panel
│   └── ai-agent (opcional: ayuda/redacción/estado)
└── ai-agent
```

## Orden de build

1. `platform-shell`
2. `pos-core` y `email-panel` (paralelo tras shell)
3. `ai-agent` (requiere shell; valor alto cuando puede leer contexto POS/email)
4. Integraciones cruzadas: factura por correo, agente consulta POS, agente ayuda en panel de correos.

## Límites de integración

- **Compartido en `shared/platform`**: auth, RBAC, errores, logging, config, DTOs comunes, auditoría.
- **No compartir**: reglas de negocio POS dentro de email/IA; credenciales SendGrid/LLM fuera de config segura; entidades JPA expuestas directo.
- **Integración por contratos internos**: servicios/interfaces, no acceso directo a tablas de otro módulo salvo repositorios propios del módulo dueño.
- **IA con permisos**: el agente solo accede a datos que el rol del usuario puede ver.

## Gate de Phase 0

Aprobar antes de avanzar:
- [x] Las 4 capacidades y sus IDs son correctos.
- [x] El dominio del agente IA es el proyecto (no trámites migratorios).
- [x] El orden de dependencias es correcto.
- [x] La integración será en una misma base con límites modulares.
- [x] Open questions de specs cerradas con ADR 0002-0011 (2026-12-02).