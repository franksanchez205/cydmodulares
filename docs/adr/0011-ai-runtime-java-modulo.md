# ADR 0011 — Runtime IA V1 como módulo Java en backend

- **Estado:** Aceptado (Phase 0)
- **Fecha:** 2026-12-02
- **Decisores:** Usuario (confirmación "continua" sobre recomendación)

## Contexto

`SPEC-ai-agent.md` debía definir si IA se implementa en Java dentro del backend o como servicio Python separado. El proyecto ya decidió base integrada con Spring Boot/Java 17 y frontend separado.

## Decisión

V1 implementará IA como **módulo Java dentro del backend Spring Boot** (`platform.ai`), con interfaces para proveedor LLM y vector store.

- Proveedores LLM (OpenAI/Anthropic) vía HTTP clients detrás de `LlmClient`.
- RAG/vector store detrás de interfaz; implementación V1 simple, extensible.
- Si en V2 se requiere ecosistema Python/ML pesado, se extrae a servicio interno con contrato HTTP/async definido por nuevo ADR.

## Consecuencias

- Menos partes móviles en V1 (un backend).
- Reutiliza auth, RBAC, auditoría, config y deploy existente.
- Menor acceso directo a librerías Python de RAG/ML; se compensa con abstracciones y proveedores HTTP.

## Reglas

- Mantener `LlmClient`, `VectorStore`, `Retriever` como interfaces.
- No acoplar lógica POS/email dentro de IA; usar servicios de lectura autorizados.
- Configuración por env vars; sin secretos en código.