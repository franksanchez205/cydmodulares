# CYD Modulares — Base integrada del proyecto

Base documental y estructural para desarrollar el proyecto integrado: **POS + Panel de correos + Agente IA**, gobernado por Spec-Driven Development.

> Estado actual: **solo documentación / estructura spec-develop**. No hay código de aplicación implementado en este workspace.

## Estructura

```text
cydmodulares/
├── README.md
├── constitucion.md                  # Fuente: reglas rectoras POS
├── agente.md                        # Fuente: app envío de correo
├── DOCUMENTACION_UNIFICADA.md       # Consolidado histórico
├── docs/
│   ├── capability-map.md            # Phase 0: mapa de capacidades y dependencias
│   └── adr/
│       └── 0001-arquitectura-integrada.md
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