# Documentacion unificada del repositorio

## 1. Alcance y lectura del documento

Este documento consolida toda la estructura y el contenido disponible en el repositorio. No sustituye los archivos fuente: define su alcance, organiza los temas comunes y registra decisiones, pendientes y relaciones entre documentos.

Los documentos disponibles son:

| Archivo | Tema principal |
|---|---|
| `agente.md` | Arquitectura, despliegue y contrato de una aplicacion Angular + Spring Boot para envio de correos mediante SendGrid. |
| `constitucion.md` | Reglas rectoras de arquitectura, dominio, seguridad y desarrollo del sistema POS CYD Modulares. |
| `llm-integration/plan.md` | Plan tecnico para incorporar LLM y RAG a un agente denominado Puente. |
| `llm-integration/spec.md` | Especificacion funcional, criterios de aceptacion y limitaciones de la integracion LLM. |
| `llm-integration/tasks.md` | Lista de tareas pendientes para implementar la integracion LLM y RAG. |

## 2. Resumen ejecutivo

El repositorio documenta tres iniciativas relacionadas con el desarrollo de software, pero no describe un unico codigo fuente integrado:

1. **Sistema POS CYD Modulares:** backend REST en Java 17 y Spring Boot 3.2.0 para gestion comercial, inventario, facturacion y reportes.
2. **Aplicacion de envio de correo:** frontend Angular 20 y backend Spring Boot 3.3.5 empaquetados juntos con Docker para enviar correos por SendGrid.
3. **Integracion LLM/RAG:** planeacion separada para convertir el agente IA en un asistente conectado a OpenAI o Anthropic y a una base de conocimiento vectorizada con información del proyecto.

No hay evidencias documentadas de que las tres aplicaciones compartan ejecucion, estructura Maven o base de datos. Deben interpretarse como lineas de trabajo independientes hasta que exista una especificacion de integracion explicita.

## 3. Estructura documentada

```text
cydmodulares/
|-- agente.md
|-- constitucion.md
`-- llm-integration/
    |-- plan.md
    |-- spec.md
    `-- tasks.md
```

## 4. Sistema POS CYD Modulares

### 4.1 Proposito

El POS centraliza las operaciones comerciales de CYD Modulares:

- autenticacion y control de acceso;
- administracion de usuarios;
- categorias y productos;
- clientes e historial comercial;
- ventas, inventario y facturacion PDF;
- tablero, reportes y exportacion.

### 4.2 Pila oficial

| Componente | Tecnologia |
|---|---|
| Lenguaje | Java 17 |
| Framework | Spring Boot 3.2.0 |
| API | Spring Web |
| Persistencia | Spring Data JPA / Hibernate |
| Seguridad | Spring Security |
| Autenticacion | JWT con `jjwt 0.11.5` |
| Construccion | Maven |
| Base de datos | MySQL |
| Pruebas | JUnit 5, Mockito y MockMvc |

La estructura objetivo sigue Maven:

```text
ProyectoS3-master (1)/
|-- pom.xml
|-- database.sql
|-- constitucion.md
|-- src/
|   |-- main/
|   |   |-- java/com/cydmodulares/pos/
|   |   |   |-- PosApplication.java
|   |   |   |-- security/
|   |   |   |-- model/
|   |   |   |-- repository/
|   |   |   |-- service/
|   |   |   |-- controller/
|   |   |   |-- dto/
|   |   |   `-- exception/
|   |   `-- resources/
|   |       `-- application.properties
|   `-- test/java/com/cydmodulares/pos/
`-- target/
```

Las fuentes deben pertenecer a `src/main/java/com/cydmodulares/pos/`. No se permiten entidades JPA expuestas directamente a clientes REST.

### 4.3 Arquitectura y reglas obligatorias

- El flujo HTTP debe ser: `Controller -> Service -> Repository -> Model`.
- Los controladores reciben y validan DTOs.
- Las respuestas no exponen entidades JPA directamente.
- Los servicios contienen las reglas de negocio y usan `@Transactional`.
- Todas las rutas `/api/**`, excepto el inicio de sesion, exigen JWT.
- Las contrasenas se cifran con `BCryptPasswordEncoder`.
- Los permisos por rol se verifican en el backend.
- Las operaciones multitabla deben ser atomicas.
- Los secretos se inyectan mediante variables de entorno:
  `DB_URL`, `DB_USER`, `DB_PASSWORD` y `JWT_SECRET`.
- Los cambios deben compilar y aprobar `mvn test`.
- Los commits siguen Conventional Commits.

### 4.4 Dominio y reglas de negocio

#### Usuarios

- Existen los perfiles `Administrador`, `Especial` y `Vendedor`.
- `usuario` es obligatorio y unico.
- Solo las cuentas con `estado = 1` pueden autenticarse.
- La cuenta desactivada debe ser rechazada.
- La contrasena es obligatoria al crear y opcional al actualizar.
- La API nunca devuelve la contrasena.
- Un inicio de sesion exitoso actualiza `ultimo_login`.

#### Categorias y productos

- Los nombres de categoria son obligatorios y deben ser unicos.
- Una categoria con productos asociados no puede eliminarse.
- Todo producto pertenece a una categoria existente.
- El codigo de producto es unico.
- Si no se proporciona codigo, se genera secuencialmente por categoria.
- `stock`, `precio_compra` y `precio_venta` son mayores o iguales a cero.
- El margen predeterminado es 40%, con:
  `precio_venta = precio_compra * (1 + porcentaje / 100)`.
- Todo producto inicia con `ventas = 0`.
- Las unidades vendidas incrementan el contador `ventas`.

#### Clientes

Son obligatorios: nombre, documento, correo electronico, telefono, direccion y fecha de nacimiento.

- Un cliente inicia con `compras = 0`.
- Cada venta incrementa sus compras segun las unidades adquiridas.
- Cada venta actualiza `ultima_compra`.

#### Ventas e inventario

- El codigo de venta comienza en `10001` si no existen ventas previas.
- Toda venta requiere un cliente existente.
- La venta vincula al usuario vendedor autenticado.
- No se permite vender sin stock ni superar el stock disponible.
- Confirmar una venta:
  - descuenta la cantidad del stock;
  - incrementa las ventas del producto;
  - incrementa las compras del cliente;
  - actualiza la ultima compra del cliente.
- Al editar o anular, primero se revierte el impacto previo y luego se aplica el nuevo estado.
- `neto` suma `precio_unitario * cantidad` de todos los items.
- `impuesto` se calcula sobre el neto.
- `total = neto + impuesto`.
- Los metodos de pago incluyen efectivo, tarjeta de credito y tarjeta de debito.
- Toda venta permite generar un PDF con comercio, NIT, Armenia, cliente, vendedor, items y totales.

#### Reportes

- Las ventas y los reportes aceptan `fechaInicial` y `fechaFinal`.
- Los indicadores incluyen totales de ventas, categorias, clientes y productos.
- Se requiere ranking de productos y ventas agrupadas por vendedor y comprador.
- Los reportes deben admitir exportacion.

### 4.5 Matriz RBAC

| Recurso | Administrador | Especial | Vendedor |
|---|---:|---:|---:|
| `POST /api/auth/login` | Publico | Publico | Publico |
| `/api/usuarios/**` | CRUD completo y activacion | Denegado | Denegado |
| `/api/categorias/**` | CRUD completo | Crear, leer y editar; sin eliminar | Solo lectura |
| `/api/productos/**` | CRUD completo | CRUD completo | Solo lectura |
| `/api/clientes/**` | CRUD completo | Denegado | Crear, leer y editar; sin eliminar |
| `/api/ventas/**` | CRUD completo y factura | Denegado | Crear, leer y factura |
| `/api/reportes/**` | Completo y exportacion | Denegado | Denegado |

### 4.6 Modelo de datos

La base `proyectos3` usa InnoDB y utf8mb4.

| Tabla | Entidad | Campos principales y relaciones |
|---|---|---|
| `usuarios` | `Usuario` | `id`; nombre; usuario unico; password BCrypt; perfil; foto; estado; ultimo_login; fecha_creacion. |
| `categorias` | `Categoria` | `id`; nombre; fecha_creacion. |
| `productos` | `Producto` | `id`; `id_categoria -> categorias(id)`; codigo; descripcion; imagen; stock; precios BigDecimal; ventas; fecha_creacion. |
| `clientes` | `Cliente` | `id`; nombre; documento; email; telefono; direccion; fecha_nacimiento; compras; ultima_compra; fecha_creacion. |
| `ventas` | `Venta` | `id`; codigo; `id_cliente -> clientes(id)`; `id_vendedor -> usuarios(id)`; productos JSON; impuesto; neto; total; metodo_pago; fecha. |

Como mejora futura, `ventas.productos` debe normalizarse en `detalle_ventas`:

```text
detalle_ventas
|-- id
|-- id_venta
|-- id_producto
|-- cantidad
|-- precio_unitario
`-- subtotal
```

Esta evolucion mejora la integridad referencial y las consultas JPA.

### 4.7 Convenciones de API y errores

- Codigos HTTP: `200`, `201`, `204`, `400`, `401`, `403`, `404`, `409`.
- Respuestas de error homogeneas mediante `ApiError`.
- Campos de `ApiError`: `timestamp`, `status`, `error`, `message`, `path`.
- Errores globales gestionados por `@RestControllerAdvice`.

### 4.8 Estado documentado de implementacion

Completado segun la constitucion:

- [ ] Base Spring Boot y Maven.
- [ ] Manejo global de excepciones.
- [ ] Pruebas base.
- [ ] Entidades JPA y repositorios base.
- [ ] Seguridad JWT y login.
- [ ] Modulo `/api/usuarios`.

Pendiente o en curso:

- [ ] Completar categorias y productos.
- [ ] Autogeneracion de codigo y margen configurable.
- [ ] CRUD de clientes.
- [ ] Venta transaccional, edicion, anulacion y validacion de stock.
- [ ] Generacion de factura PDF.
- [ ] Dashboard y reportes.
- [ ] Exportacion de reportes.

## 5. Aplicacion de envio de correo

### 5.1 Objetivo

Permite completar un formulario reactivo, enviar un correo mediante SendGrid y registrar una auditoria del mensaje.

Flujo:

```text
Navegador
  -> Angular estatico
  -> Spring Boot REST
  -> SendGrid API v3
  -> Destinatario
```

Ademas, el backend persiste el registro del correo en una base de datos.

### 5.2 Pila

| Capa | Tecnologia |
|---|---|
| Frontend | Angular 20, Standalone Components, Reactive Forms, HttpClient |
| Backend | Spring Boot 3.3.5, Java 17, Spring MVC, Spring Data JPA, Hibernate, Maven 3.9 |
| Email | SendGrid API v3 y `sendgrid-java 4.10.2` |
| Base de datos | H2 en desarrollo y Render; compatible con MySQL |
| Contenedor | Docker, build multi-stage |
| Imagen | Docker Hub |
| Hosting | Render Web Service |

### 5.3 Arquitectura

- Angular se compila dentro de `src/main/resources/static/`.
- Spring Boot sirve la SPA y la API desde el mismo host y puerto.
- La ruta de API de produccion es relativa: `/api/emails`.
- Desarrollo local separa Angular en el puerto 4200 y Spring Boot en el puerto 8080.
- En desarrollo se habilita CORS para `http://localhost:4200`.
- En produccion no debe requerirse CORS.
- No debe existir `@GetMapping("/")` en un controlador.
- Los endpoints de diagnostico son `/api/status` y `/api/emails/health`.

### 5.4 Estructura objetivo

```text
ServelessEnvioCorreo/
|-- .vscode/launch.json
|-- frontend/
|   |-- src/app/components/email-form/
|   |-- src/app/services/email.service.ts
|   |-- src/app/models/
|   |-- src/environments/
|   `-- angular.json
|-- backend/
|   |-- src/main/java/com/serveless/envio/
|   |   |-- config/
|   |   |-- controller/
|   |   |-- service/
|   |   |-- repository/
|   |   |-- model/
|   |   `-- exception/
|   |-- src/main/resources/application.yml
|   `-- pom.xml
|-- Dockerfile
|-- render.yaml
`-- agente.md
```

### 5.5 Contrato REST

#### `POST /api/emails`

Cuerpo:

```json
{
  "to": "destinatario@example.com",
  "toName": "Nombre Destinatario",
  "subject": "Asunto del correo",
  "message": "<p>Contenido HTML o texto plano</p>"
}
```

Respuestas:

| Estado | Significado |
|---|---|
| `200` | SendGrid acepto y encolo el correo. |
| `400` | Validacion fallida: campo requerido, email invalido o longitud excedida. |
| `502` | SendGrid rechazo la solicitud o la comunicacion externa fallo. |
| `500` | Error interno o fallo de persistencia. |

#### `GET /api/emails/health`

Usado por Render.

```json
{"status": "ok"}
```

#### `GET /api/status`

```json
{"status": "ok", "service": "envio-correo"}
```

### 5.6 Variables de entorno

| Variable | Estado | Uso |
|---|---|---|
| `SENDGRID_API_KEY` | Obligatoria | API key de SendGrid con permiso Mail Send. |
| `SENDGRID_FROM` | Obligatoria | Remitente verificado en SendGrid. |
| `SENDGRID_FROM_NAME` | Opcional | Nombre visible del remitente. |
| `PORT` | Opcional | Puerto HTTP; Render lo proporciona. |
| `DB_URL` | Opcional | URL JDBC; el valor predeterminado documentado usa H2. |

Consideraciones criticas:

- La clave SendGrid debe copiarse limpia y sin textos anexos de la interfaz.
- El remitente debe estar verificado en SendGrid.
- `SENDGRID_FROM` debe coincidir exactamente con el remitente autenticado.

### 5.7 Construccion Docker

El Dockerfile debe usar tres etapas:

1. Compilar Angular con Node 20.
2. Copiar el bundle Angular a los recursos estaticos de Spring Boot y generar el JAR con Maven.
3. Ejecutar el JAR con Eclipse Temurin JRE 17.

Comandos documentados:

```bash
docker build -t juliethc/enviocorreo:latest .
docker push juliethc/enviocorreo:latest
```

Ejemplo de ejecucion:

```bash
docker run -p 8080:8080 \
  -e SENDGRID_API_KEY="<clave-real>" \
  -e SENDGRID_FROM="<remitente-verificado>" \
  juliethc/enviocorreo:latest
```

### 5.8 Despliegue en Render

1. Crear un Web Service con una imagen existente o runtime Docker.
2. Configurar las variables de entorno.
3. Guardar cambios para reiniciar el contenedor.
4. Configurar `/api/emails/health` como Health Check Path.
5. Revisar logs para detectar una API key no configurada.

### 5.9 Estado de implementacion

La lista documentada cubre:

- estructura frontend/backend;
- CORS;
- formulario reactivo;
- rutas relativas de produccion;
- persistencia;
- integracion SendGrid;
- remitente verificado;
- ruta de SPA;
- Docker multi-stage;
- Docker Hub;
- Render.

No existe evidencia en los archivos disponibles de que todos los puntos hayan sido completados.

## 6. Integracion LLM y RAG

### 6.1 Objetivo

El agente IA del proyecto debe usar un LLM real y una base de conocimiento RAG con información y documentación del proyecto, reemplazando los stubs existentes.

Usuarios objetivo:

- usuarios que necesitan consultar información y funcionamiento del proyecto;
- desarrolladores que necesitan seleccionar y probar proveedores LLM.

### 6.2 Pila y componentes

| Componente | Opcion documentada |
|---|---|
| LLM | OpenAI `gpt-4o` o Anthropic `claude-sonnet-4` |
| Embeddings | OpenAI `text-embedding-3-small` |
| Vector store | pgvector o ChromaDB |
| Orquestacion | LangChain o LlamaIndex, opcional |

Componentes requeridos:

```text
src/
|-- agent/llm_client.py
`-- knowledge/
    |-- vector_store.py
    `-- ingest.py
```

- `llm_client.py`: interfaz unificada para OpenAI y Anthropic.
- `vector_store.py`: acceso al almacenamiento vectorial.
- `ingest.py`: ingesta de información y documentación del proyecto.
- `ReasoningEngine`: extension para integrar LLM y RAG reales.

### 6.3 Historias de usuario

- El agente responde con informacion real sobre el funcionamiento y los datos del proyecto.
- Las respuestas citan las fuentes o documentación aplicables.
- El proveedor LLM es configurable.
- El RAG usa una base vectorial real.

### 6.4 Criterios de aceptacion

- [ ] Usa un LLM real para razonar y responder.
- [ ] Consulta una base de conocimiento con información y documentación del proyecto.
- [ ] Incluye citas de la normativa aplicable.
- [ ] Permite configurar OpenAI o Anthropic.
- [ ] Incluye pruebas unitarias de LLM y RAG.
- [ ] Mantiene al menos 80% de cobertura en los modulos nuevos.

### 6.5 Estrategia de pruebas

- Unitarias: mock del LLM y del vector store.
- Integracion: consulta real al LLM usando API key.
- E2E: flujo completo con respuesta real.
- Verificacion final de todos los criterios de aceptacion.

### 6.6 Lista de tareas

- [ ] T1: implementar cliente LLM unificado.
- [ ] T2: implementar vector store con almacenamiento inicial en memoria y extensibilidad a pgvector o ChromaDB.
- [ ] T3: implementar ingesta de información y documentación del proyecto.
- [ ] T4: integrar el LLM real y el RAG real en `ReasoningEngine`.
- [ ] T5: crear pruebas unitarias con mocks.
- [ ] T6: crear pruebas de integracion.
- [ ] T7: crear pruebas E2E.
- [ ] T8: verificar criterios de aceptacion.

### 6.7 Fuera de alcance

- Fine-tuning del modelo.
- Soporte multiidioma.
- Caché de respuestas.

## 7. Gobernanza, calidad y seguridad transversal

### 7.1 Transversal al POS

- Arquitectura por capas.
- Spring Security, JWT y BCrypt.
- Variables de entorno para secretos.
- Pruebas automatizadas.
- Compilacion y test obligatorios antes de integrar cambios.
- Responsabilidad de vendedor en operaciones comerciales.
- Atomicidad en ventas, productos y clientes.

### 7.2 Transversal al correo

- Separacion de desarrollo local y produccion.
- Sin CORS innecesario en produccion.
- Un solo artefacto ejecutable.
- Secrets fuera del codigo.
- Health checks.
- Registro Docker versionado.

### 7.3 Transversal al LLM

- El proveedor debe ser configurable.
- Deben existir capas reemplazables para mock, integracion y produccion.
- Las respuestas deben estar respaldadas por citas.
- Las pruebas nuevas deben alcanzar la cobertura acordada.

## 8. Observaciones de consistencia

- `constitucion.md` define el POS como proyecto principal de CYD Modulares, pero el resto de documentos describe sistemas independientes.
- Los nombres de repositorio difieren: `ProyectoS3-master (1)`, `ServelessEnvioCorreo` y `agente Puente`.
- Las versiones Spring Boot difieren: 3.2.0 para el POS y 3.3.5 para el sistema de correo.
- El contenido disponible no incluye codigo fuente ejecutable ni configuraciones reales, solo documentacion de arquitectura y trabajo pendiente.
- El nombre del directorio actual es `cydmodulares`, pero no contiene una estructura Maven o un proyecto Angular real segun el inventario observado.
- Las rutas y marcas Docker contienen diferencias entre identificadores y ejemplos; deben confirmarse antes de desplegar.
- La informacion de SendGrid incluye referencias operativas y nombres reales de remitente en los documentos fuente; este consolidado utiliza referencias genericas y evita propagar secretos.
- El modelo de ventas del POS usa JSON para items y el documento recomienda una normalizacion mediante `detalle_ventas`.

## 9. Prioridades sugeridas por dependencias

1. Determinar si las iniciativas son modulos independientes o parte de un unico repositorio.
2. Congelar la estructura real de carpetas y archivos del proyecto POS.
3. Completar seguridad, usuarios y modulo comercial del POS.
4. Completar categorias, productos, clientes y ventas antes de reportes.
5. Normalizar el detalle de ventas.
6. Consolidar el despliegue Angular/Spring Boot de correo solo si este proyecto permanece dentro del repositorio.
7. Implementar el cliente LLM, el vector store y el ReasoningEngine.
8. Completar unitarias, integracion, E2E y criterios de aceptacion del RAG.
