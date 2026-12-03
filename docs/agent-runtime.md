# Agente IA — runtime y operación

Documento operativo del módulo `ai` (ADR 0009–0011). Explica cómo se configura, qué
contratos expone y qué límites aplica en V1.

## Contratos

| Método | Ruta | RBAC | Descripción |
|---|---|---|---|
| `POST` | `/api/agente/chat` | Admin, Especial, Vendedor | Responde una pregunta con RAG, citas y auditoría. |
| `GET` | `/api/agente/logs` | Admin | Últimas 50 consultas auditadas. |
| `GET` | `/api/agente/health` | Público | Estado del servicio. |

`POST /api/agente/chat` recibe:

```json
{
  "message": "¿Cómo se calcula el impuesto de una venta?",
  "historial": [{ "role": "user", "content": "Hola" }]
}
```

Responde:

```json
{
  "id": 12,
  "answer": "El impuesto se calcula sobre el neto con la tasa configurada...",
  "citations": [
    { "source": "SPEC-pos-core.md", "section": "Ventas", "snippet": "..." }
  ],
  "provider": "local-rag",
  "grounded": true
}
```

## Configuración

| Variable | Valores | Efecto |
|---|---|---|
| `LLM_PROVIDER` | `local`, `openai`, `anthropic` | Sin proveedor externo, responde de forma extractiva con RAG. |
| `LLM_API_KEY` | clave del proveedor | Habilita respuestas generadas por LLM. |
| `LLM_MODEL` | modelo | Default por proveedor (`gpt-4o-mini`, `claude-3-5-sonnet-latest`). |
| `LLM_BASE_URL` | URL | Permite proxies o gateways compatibles. |
| `AI_DOCS_PATHS` | rutas separadas por coma | Documentos indexados al arrancar; si no hay archivos usa el conocimiento integrado. |

El proveedor se selecciona en `LlmClientConfig`. Si el proveedor falla en tiempo de
ejecución, el servicio degrada a la respuesta extractiva local y registra el fallo;
nunca devuelve un error 500 al usuario por una caída del LLM.

## Guardrails

- `DomainGuard` bloquea preguntas sobre trámites migratorios, visados, pasaportes,
  extranjería, ciudadanía o asilo, y responde con el límite de alcance.
- Si el retrieval no supera el umbral mínimo, responde que no hay evidencia
  suficiente y no genera citas.
- Las citas provienen de los fragmentos recuperados o del contexto operativo; nunca
  se inventan fuentes.
- El agente es de solo lectura: no crea ventas, no envía correos ni ejecuta acciones.
- `OperationalContextService` entrega datos en vivo según perfil:
  - Admin: productos, ventas, clientes y correos.
  - Especial: productos y correos.
  - Vendedor: productos y ventas.
- Cada consulta se guarda en `ai_query_logs` (pregunta, respuesta recortada,
  proveedor, citas, perfil, usuario y fecha).

## Límite de solicitudes

`RateLimitInterceptor` aplica una ventana deslizante por usuario a
`POST /api/emails`, `POST /api/ventas/{id}/factura/email` y
`POST /api/agente/chat`. Al exceder el límite responde `429` con el formato
`ApiError`. Se configura con `RATE_LIMIT_MAX` y `RATE_LIMIT_WINDOW`.

## Despliegue

1. Cargar `LLM_PROVIDER` y `LLM_API_KEY` en el entorno del backend.
2. Verificar `GET /api/agente/health` → `{"status":"ok"}`.
3. Iniciar sesión con un usuario autorizado y probar una pregunta del dominio.
4. Revisar `GET /api/agente/logs` con un administrador para confirmar auditoría.

En producción, servir el bundle Angular desde el mismo host que `/api` para evitar
CORS; si se separan, ajustar `app.cors.allowed-origins`.
