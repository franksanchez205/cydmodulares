# Spec: AI Agent â€” V1

**Estado:** Implementado (Fase D)  
**MÃ³dulo:** `ai-agent`  
**Depende de:** `platform-shell`; integra con `pos-core` y `email-panel` por contratos/servicios de lectura autorizados  
**Fuente:** `llm-integration/spec.md`, `llm-integration/plan.md`, `llm-integration/tasks.md` (adaptado al dominio del proyecto)

## Objective

Integrar un agente IA dentro de la misma base del proyecto para responder preguntas y asistir en tareas sobre el funcionamiento, documentaciÃ³n y datos operativos permitidos del proyecto CYD Modulares (POS, panel de correos, plataforma).

**Usuarios:** autenticados por rol (ADR 0003). Administrador: usar + config/auditorÃ­a; Especial: usar; Vendedor: usar, limitado a datos permitidos por su RBAC.

**Ã‰xito:** el agente responde con informaciÃ³n Ãºtil del proyecto, usando LLM configurable y RAG con citas de fuentes del proyecto.

## Tech Stack

- Backend: Java 17, Spring Boot 3.2.x (integrado a plataforma) **o** servicio Python aislado con contrato interno â€” definir por ADR. Default propuesto: mÃ³dulo Java para base Ãºnica; adaptador a proveedor LLM por HTTP.
- LLM: OpenAI o Anthropic, configurable por env.
- Embeddings: proveedor configurable (default sugerido OpenAI `text-embedding-3-small`).
- Vector store: abstracciÃ³n; implementaciÃ³n V1 en memoria/persistencia local simple, extensible a pgvector/ChromaDB.
- Frontend: Angular chat/panel dentro del shell.

## Commands

```bash
# Backend
cd backend
mvn clean test

# Si se adopta servicio Python para IA (decisiÃ³n ADR)
cd services/ai-agent
python -m pytest
```

## Project Structure

```text
backend/src/main/java/com/cydmodulares/platform/ai/
  chat/            # controller, DTOs, sesiÃ³n de chat
  llm/             # LlmClient, OpenAiClient, AnthropicClient, provider factory
  rag/             # VectorStore, Retriever, IngestService, DocumentChunk
  knowledge/       # ingestiÃ³n docs del proyecto y fuentes autorizadas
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

Convenciones: proveedor detrÃ¡s de interfaz; prompts/sistema versionados; sin exponer secretos; respuestas con citas cuando usan RAG.

## Testing Strategy

- **Unit:** LlmClient factory, retrieval ranking, prompt assembly, manejo de proveedor no configurado (mocks).
- **Integration:** consulta real a proveedor con API key en entorno controlado.
- **E2E:** pregunta de usuario -> RAG -> LLM -> respuesta con citas.
- **Security:** el agente no devuelve datos fuera del rol/permisos del usuario.
- Cobertura objetivo: >=80% en mÃ³dulos nuevos de IA.

## Boundaries

- **Always:** configurar proveedor por env; incluir citas/fuentes cuando la respuesta use conocimiento indexado; aplicar RBAC a datos consultados; registrar auditorÃ­a de consultas/configuraciÃ³n.
- **Ask first:** habilitar acciones write (crear venta, enviar correo) desde el agente; indexar datos sensibles; usar proveedores externos adicionales.
- **Never:** exponer API keys, responder con datos no autorizados, inventar citas, ejecutar acciones destructivas sin confirmaciÃ³n explÃ­cita.

## Domain Scope (ajustado)

El agente IA **solo** asiste sobre el proyecto CYD Modulares:
- funcionamiento del POS, reglas de negocio, RBAC, flujos de venta/inventario;
- uso del panel de correos, estados y auditorÃ­a;
- documentaciÃ³n y arquitectura del proyecto.

Queda fuera: trÃ¡mites migratorios, normativa migratoria, dominios ajenos al proyecto.

## Success Criteria

- [x] Proveedor LLM configurable (`OPENAI`/`ANTHROPIC`) por variables de entorno.
- [x] Endpoint de chat autenticado responde usando LLM real cuando estÃ¡ configurado.
- [x] RAG consulta base vectorial con documentaciÃ³n/informaciÃ³n del proyecto.
- [x] Respuestas con conocimiento indexado incluyen citas/fuentes.
- [x] Si no hay evidencia, el agente lo declara y no inventa citas.
- [x] Pruebas unitarias mockean LLM y vector store; integraciÃ³n/E2E cubren flujo real.
- [x] Cobertura >=80% en módulos nuevos de IA (JaCoCo AI total 93.2%, 2026-12-02).

## Out of Scope (Deferred)

- Fine-tuning â€” V2.
- Multi-idioma â€” V2.
- CachÃ© semÃ¡ntica de respuestas â€” V2.
- Acciones autÃ³nomas write sin confirmaciÃ³n â€” V2.

## Open Questions

- [x] RBAC IA definido por ADR 0003: Admin (usar+config/auditorÃ­a), Especial (usar), Vendedor (usar, solo datos permitidos por RBAC).
- [x] Agente IA V1 solo lectura; no ejecuta acciones write. Acciones futuras con confirmaciÃ³n explÃ­cita (ADR 0009, 2026-12-02).
- [x] Fuentes V1: docs/spec/ADRs del proyecto indexadas; datos POS/email en vivo por consulta read-only autorizada con RBAC/auditorÃ­a (ADR 0010, 2026-12-02).
- [x] Runtime IA V1: mÃ³dulo Java dentro del backend Spring Boot, con interfaces extensibles (ADR 0011, 2026-12-02).
