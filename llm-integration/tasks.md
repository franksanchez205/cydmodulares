# Tasks: Integración LLM / Agente IA del Proyecto — V1

## Tareas

- [ ] T1: Definir ADR de runtime IA (módulo backend Java o servicio interno) y contrato.  
  - **Aceptación**: decisión documentada; impacto en estructura y tooling claro.  
  - **Verificar**: ADR aprobado en `docs/adr/`.

- [ ] T2: Implementar cliente LLM unificado (OpenAI/Anthropic).  
  - **Aceptación**: interfaz común, factory por env, manejo de errores/timeouts.  
  - **Verificar**: tests unitarios con mocks de proveedores.

- [ ] T3: Implementar vector store para RAG (in-memory V1, extensible a pgvector/ChromaDB).  
  - **Aceptación**: interfaz `index/search/delete`, metadatos de fuente, tests.  
  - **Verificar**: tests unitarios de indexación y búsqueda.

- [ ] T4: Implementar ingesta de información y documentación del proyecto.  
  - **Aceptación**: carga fuentes del proyecto, chunking, embeddings, metadatos de cita.  
  - **Verificar**: test de ingesta con docs de ejemplo y citas trazables.

- [ ] T5: Extender/crear ReasoningEngine para usar LLM real y RAG real.  
  - **Aceptación**: consulta recupera contexto, llama LLM, retorna respuesta + citas.  
  - **Verificar**: test unitario/E2E con mocks y caso “sin evidencia”.

- [ ] T6: Exponer endpoint de chat autenticado con RBAC.  
  - **Aceptación**: endpoint protegido, valida rol/permisos, no filtra datos no autorizados.  
  - **Verificar**: tests MockMvc/API de auth, 401/403 y respuesta válida.

- [ ] T7: Tests unitarios e integración.  
  - **Aceptación**: mock LLM/vector store; integración real con API key en entorno controlado.  
  - **Verificar**: suite verde; cobertura >=80% en módulos nuevos.

- [ ] T8: E2E y verificación de criterios de aceptación.  
  - **Aceptación**: flujo completo con respuesta real y citas; checklist de criterios completo.  
  - **Verificar**: E2E pasa y criterios de `spec.md` marcados.