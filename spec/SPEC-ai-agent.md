# Spec: AI Agent — V1

**Estado:** Draft para revisión humana  
**Módulo:** `ai-agent`  
**Depende de:** `platform-shell`; integra con `pos-core` y `email-panel` por contratos/servicios de lectura autorizados  
**Fuente:** `llm-integration/spec.md`, `llm-integration/plan.md`, `llm-integration/tasks.md` (adaptado al dominio del proyecto)

## Objective

Integrar un agente IA dentro de la misma base del proyecto para responder preguntas y asistir en tareas sobre el funcionamiento, documentación y datos operativos permitidos del proyecto CYD Modulares (POS, panel de correos, plataforma).

**Usuarios:** autenticados por rol (ADR 0003). Administrador: usar + config/auditoría; Especial: usar; Vendedor: usar, limitado a datos permitidos por su RBAC.

**Éxito:** el agente responde con información útil del proyecto, usando LLM configurable y RAG con citas de fuentes del proyecto.

## Tech Stack

- Backend: Java 17, Spring Boot 3.2.x (integrado a plataforma) **o** servicio Python aislado con contrato interno — definir por ADR. Default propuesto: módulo Java para base única; adaptador a proveedor LLM por HTTP.
- LLM: OpenAI o Anthropic, configurable por env.
- Embeddings: proveedor configurable (default sugerido OpenAI `text-embedding-3-small`).
- Vector store: abstracción; implementación V1 en memoria/persistencia local simple, extensible a pgvector/ChromaDB.
- Frontend: Angular chat/panel dentro del shell.

## Commands

```bash
# Backend
cd backend
mvn clean test

# Si se adopta servicio Python para IA (decisión ADR)
cd services/ai-agent
python -m pytest
```

## Project Structure

```text
backend/src/main/java/com/cydmodulares/platform/ai/
  chat/            # controller, DTOs, sesión de chat
  llm/             # LlmClient, OpenAiClient, AnthropicClient, provider factory
  rag/             # VectorStore, Retriever, IngestService, DocumentChunk
  knowledge/       # ingestión docs del proyecto y fuentes autorizadas
  service/         # ReasoningEngine/AssistantService
frontend/src/app/ai-agent/
  chat/
  services/
  models/
```

## Code Style

```java
public interface LlmClient {
  LlmResponse complete(LlmRequest request);
}

public record AssistantAnswer(String answer, List<SourceCitation> citations, String provider) {}
```

Convenciones: proveedor detrás de interfaz; prompts/sistema versionados; sin exponer secretos; respuestas con citas cuando usan RAG.

## Testing Strategy

- **Unit:** LlmClient factory, retrieval ranking, prompt assembly, manejo de proveedor no configurado (mocks).
- **Integration:** consulta real a proveedor con API key en entorno controlado.
- **E2E:** pregunta de usuario -> RAG -> LLM -> respuesta con citas.
- **Security:** el agente no devuelve datos fuera del rol/permisos del usuario.
- Cobertura objetivo: >=80% en módulos nuevos de IA.

## Boundaries

- **Always:** configurar proveedor por env; incluir citas/fuentes cuando la respuesta use conocimiento indexado; aplicar RBAC a datos consultados; registrar auditoría de consultas/configuración.
- **Ask first:** habilitar acciones write (crear venta, enviar correo) desde el agente; indexar datos sensibles; usar proveedores externos adicionales.
- **Never:** exponer API keys, responder con datos no autorizados, inventar citas, ejecutar acciones destructivas sin confirmación explícita.

## Domain Scope (ajustado)

El agente IA **solo** asiste sobre el proyecto CYD Modulares:
- funcionamiento del POS, reglas de negocio, RBAC, flujos de venta/inventario;
- uso del panel de correos, estados y auditoría;
- documentación y arquitectura del proyecto.

Queda fuera: trámites migratorios, normativa migratoria, dominios ajenos al proyecto.

## Success Criteria

- [ ] Proveedor LLM configurable (`OPENAI`/`ANTHROPIC`) por variables de entorno.
- [ ] Endpoint de chat autenticado responde usando LLM real cuando está configurado.
- [ ] RAG consulta base vectorial con documentación/información del proyecto.
- [ ] Respuestas con conocimiento indexado incluyen citas/fuentes.
- [ ] Si no hay evidencia, el agente lo declara y no inventa citas.
- [ ] Pruebas unitarias mockean LLM y vector store; integración/E2E cubren flujo real.
- [ ] Cobertura >=80% en módulos nuevos de IA.

## Out of Scope (Deferred)

- Fine-tuning — V2.
- Multi-idioma — V2.
- Caché semántica de respuestas — V2.
- Acciones autónomas write sin confirmación — V2.

## Open Questions

- [x] RBAC IA definido por ADR 0003: Admin (usar+config/auditoría), Especial (usar), Vendedor (usar, solo datos permitidos por RBAC).
- [x] Agente IA V1 solo lectura; no ejecuta acciones write. Acciones futuras con confirmación explícita (ADR 0009, 2026-12-02).
- [x] Fuentes V1: docs/spec/ADRs del proyecto indexadas; datos POS/email en vivo por consulta read-only autorizada con RBAC/auditoría (ADR 0010, 2026-12-02).
- ¿Se implementa IA en Java dentro del backend o como servicio Python separado en la misma base? (afecta estructura y tooling).