# Plan: Integración LLM / Agente IA del Proyecto — V1

## Stack

- LLM: OpenAI (gpt-4o) o Anthropic (claude-sonnet-4) — configurable por env.
- Embeddings: OpenAI `text-embedding-3-small` (configurable por interfaz).
- RAG: vector store con interfaz abstracta; V1 in-memory/local, extensible a pgvector/ChromaDB.
- Integración: módulo dentro del backend de la plataforma (o servicio interno con contrato definido por ADR).

## Componentes

- `src/ai/llm/llm_client`: interfaz unificada para OpenAI/Anthropic.
- `src/ai/rag/vector_store`: almacenamiento y búsqueda vectorial.
- `src/ai/knowledge/ingest`: ingesta de información y documentación del proyecto.
- `src/ai/service/reasoning_engine`: orquestación LLM + RAG + citas.
- `src/ai/chat/api`: endpoint autenticado de chat con RBAC.

## Diseño

1. **Provider factory**: selecciona proveedor por `LLM_PROVIDER`.
2. **Ingesta**: carga docs/specs/reglas del proyecto, genera chunks, embeddings y metadatos de fuente.
3. **Retrieval**: busca chunks relevantes por consulta, filtra por permisos/alcance.
4. **Respuesta**: arma prompt con contexto recuperado, llama LLM, devuelve respuesta + citas.
5. **Guardrails**: si no hay evidencia, declarar incertidumbre; no inventar citas; no exponer datos no autorizados.

## Pruebas

- **Unit**: mock del LLM y del vector store; factory, retrieval, prompt assembly.
- **Integration**: consulta real al LLM (con API key en entorno controlado).
- **E2E**: flujo completo chat -> RAG -> LLM -> respuesta con citas.
- **Security**: verificación de RBAC y no exposición de secretos.

## Riesgos

- Respuestas alucinadas: mitigar con RAG, citas obligatorias y “sin evidencia”.
- Fuga de datos: filtrar por RBAC antes de incluir contexto.
- Coste/latencia LLM: límites de tokens, timeout, observabilidad.