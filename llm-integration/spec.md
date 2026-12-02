# Spec: Integración LLM / Agente IA del Proyecto — V1

## Objetivo

Integrar un agente IA en la base del proyecto CYD Modulares para responder con información real sobre el funcionamiento, documentación y datos operativos permitidos del proyecto. El agente debe usar un LLM real (OpenAI o Anthropic) y una base de conocimiento RAG, reemplazando stubs actuales.

## Alcance

- Asistente IA dentro de la plataforma integrada (POS, panel de correos, shell).
- Respuestas basadas en documentación y fuentes del proyecto.
- Citas/fuentes en respuestas que usen conocimiento indexado.
- Proveedor LLM configurable por entorno.

## Historias de usuario

- Como usuario, quiero que el agente responda con información real sobre el funcionamiento y los datos del proyecto.
- Como usuario, quiero que el agente cite las fuentes o documentación del proyecto aplicables.
- Como administrador/desarrollador, quiero poder elegir el proveedor de LLM (OpenAI/Anthropic).
- Como desarrollador, quiero que el RAG use una base de datos vectorial real y extensible.

## Criterios de aceptación

- [ ] El agente usa un LLM real para razonar y responder.
- [ ] El RAG consulta una base de conocimiento con información y documentación del proyecto.
- [ ] Las respuestas incluyen citas de las fuentes o documentación aplicables.
- [ ] El proveedor de LLM es configurable (OpenAI/Anthropic) por variables de entorno.
- [ ] El agente respeta RBAC: solo expone datos permitidos al rol del usuario.
- [ ] Hay pruebas unitarias para la integración LLM y RAG.
- [ ] Cobertura de tests >= 80% en los módulos nuevos.

## Fuera de alcance

- Trámites migratorios o normativa migratoria (dominio ajeno al proyecto).
- Fine-tuning del modelo (V2).
- Multi-idioma (V2).
- Caché semántica de respuestas (V2).
- Acciones autónomas destructivas o write sin confirmación (V2).