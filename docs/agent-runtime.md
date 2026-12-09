# Agente IA — runtime y operación

Documento operativo del módulo `ai` (ADR 0009–0011). Explica cómo se configura, qué
contratos expone y qué límites aplica en V1.

## Contratos

| Método | Ruta | RBAC | Descripción |
|---|---|---|---|
| `POST` | `/api/agente/chat` | Admin, Especial, Vendedor | Conversa con RAG, citas y auditoría; mantiene el hilo con el historial y consulta la web si el usuario lo pide explícitamente. |
| `POST` | `/api/agente/resumen-ejecutivo` | Admin | Pipeline secuencial (consolidado → análisis → resumen) sobre ventas confirmadas del período. |
| `GET` | `/api/agente/logs` | Admin | Últimas 50 consultas auditadas. |
| `GET` | `/api/agente/health` | Público | Estado del servicio. |

`POST /api/agente/chat` recibe:

```json
{
  "message": "Busca en internet tendencias de muebles modulares",
  "historial": [{ "role": "user", "content": "Hola" }],
  "buscarWeb": true
}
```

`buscarWeb` es opcional: la consulta web también se activa si el mensaje lo pide
explícitamente («busca en internet», «consulta en la web», etc.).

### Conversación

El agente mantiene una conversación natural y continua: el frontend envía los últimos
10 mensajes en `historial` (máximo 2000 caracteres por mensaje) y el prompt los usa para
resolver seguimientos («eso», «y ahora», «el mismo cliente»). El cliente recorta con
elipsis las respuestas largas antes de reenviarlas, de modo que un turno anterior nunca
invalide el siguiente. Las respuestas son frases completas con el dato, su
explicación y un siguiente paso o pregunta breve; no se responde de forma telegráfica.
Con `LLM_PROVIDER=local` la respuesta es extractiva (sin generación), pero se redacta
en prosa y ofrece continuar la conversación; para el estilo conversacional completo
se recomienda un proveedor generativo (`gemini`, `openai` o `anthropic`).

### Informes de negocio

Las preguntas operativas (ventas, inventario, clientes o correos) generan un informe
independiente por consulta, no un bloque global reutilizado. `OperationalContextService`
detecta el área y el período, limita los datos al perfil del usuario y redacta el
informe con: respuesta directa, KPIs, hallazgos, riesgos y acciones sugeridas. En estas
consultas no se recupera documentación técnica: la respuesta se basa solo en datos del
POS y en sus reglas.

- Áreas: ventas, inventario, clientes y correos. Una consulta puede abarcar varias áreas
  («informe integral», «panorama del negocio»); si no se nombra un área pero se pide un
  informe, se asume el alcance completo permitido.
- Períodos: hoy, últimos 7 días, este mes, este año e histórico (por defecto).
- Alcance por perfil: Admin ve todas las áreas; Especial, inventario y correos;
  Vendedor, inventario y ventas. Si se pide un área no autorizada, el informe lo indica
  y no mezcla datos ajenos.
- Reglas del POS aplicadas en el informe: solo las ventas `CONFIRMADA` suman; se usan
  `neto`, `impuesto` y `total` persistidos por venta; una anulación revierte stock y
  unidades; `cliente.compras` cuenta unidades, no tickets; el margen por producto es
  `(precioVenta − precioCompra) / precioCompra × 100`; stock bajo es 3 unidades o menos;
  el método de pago se agrupa sin distinguir mayúsculas; en correos solo se exponen
  estados y causas, nunca direcciones de destinatarios.
- Con `LLM_PROVIDER=local` el informe se devuelve con proveedor `local-negocio`; si la
  consulta incluye búsqueda web explícita, `local-negocio+web`. Con un proveedor
  generativo el prompt pide el mismo informe de analista y prohíbe citar documentación.
  Si el LLM falla, se devuelve el informe local en lugar de un error.

Las preguntas de uso o procedimiento («cómo registro una venta», «dónde configuro el
IVA») no generan informe de negocio y siguen respondiéndose con el RAG documental.

`POST /api/agente/resumen-ejecutivo` recibe `{ "desde": "2026-11-01", "hasta": "2026-11-30" }`
y devuelve `periodo`, `resumen`, `consolidado`, `analisis` y `proveedor`. Requiere un
proveedor LLM configurado y al menos una venta `CONFIRMADA` en el rango.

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
| `LLM_PROVIDER` | `local`, `gemini`, `openai`, `anthropic` | Sin proveedor externo, responde con RAG extractivo y devuelve los informes de negocio con `local-negocio`. |
| `LLM_API_KEY` | clave del proveedor | Habilita respuestas generadas por LLM. |
| `LLM_MODEL` | modelo | Default por proveedor (`gpt-4o-mini`, `claude-3-5-sonnet-latest`). |
| `LLM_BASE_URL` | URL | Permite proxies o gateways compatibles. |
| `AI_DOCS_PATHS` | rutas separadas por coma | Documentos indexados al arrancar; si no hay archivos usa el conocimiento integrado. |
| `WEB_SEARCH_ENABLED` | `true`/`false` | Habilita consultas web explícitas. |
| `WEB_SEARCH_PROVIDER` | `wikipedia`, `tavily` | Wikipedia no requiere API key; Tavily la exige. |
| `WEB_SEARCH_API_KEY` | clave de Tavily | Solo con `WEB_SEARCH_PROVIDER=tavily`. |
| `WEB_SEARCH_MAX_RESULTADOS`, `WEB_SEARCH_TIMEOUT_SECONDS` | enteros | Límite de resultados y timeout HTTP (default 4 / 6 s). |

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
- La consulta web solo se ejecuta si el usuario la pide explícitamente; los resultados
  se marcan como contenido externo no confiable, se citan con su URL y nunca se tratan
  como datos internos. La búsqueda bloquea correos, teléfonos y otros datos personales.
- `ResumenEjecutivoCrew` valida antes de llamar al LLM (totales = neto + impuesto, tasa
  por venta, ítems y precios) y después descarta salidas con correos o términos de
  credenciales. Anonimiza vendedores y no expone clientes individuales.
- `OperationalContextService` entrega el informe de negocio por consulta según perfil:
  - Admin: ventas, inventario, clientes y correos.
  - Especial: inventario y correos.
  - Vendedor: inventario y ventas.
- Cada consulta se guarda en `ai_query_logs` (pregunta, respuesta recortada,
  proveedor, citas, perfil, usuario y fecha).

## Límite de solicitudes

`RateLimitInterceptor` aplica una ventana deslizante por usuario a
`POST /api/emails`, `POST /api/ventas/{id}/factura/email`,
`POST /api/agente/chat` y `POST /api/agente/resumen-ejecutivo`. Al exceder el límite
responde `429` con el formato `ApiError`. Se configura con `RATE_LIMIT_MAX` y
`RATE_LIMIT_WINDOW`.

## Despliegue

1. Cargar `LLM_PROVIDER` y `LLM_API_KEY` en el entorno del backend.
2. Verificar `GET /api/agente/health` → `{"status":"ok"}`.
3. Iniciar sesión con un usuario autorizado y probar una pregunta del dominio; con un
   administrador, generar `POST /api/agente/resumen-ejecutivo` para un período con ventas.
4. Revisar `GET /api/agente/logs` con un administrador para confirmar auditoría.

En producción, servir el bundle Angular desde el mismo host que `/api` para evitar
CORS; si se separan, ajustar `app.cors.allowed-origins`.
