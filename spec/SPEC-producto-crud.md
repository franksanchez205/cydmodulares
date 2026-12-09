# Spec: Ingreso y CRUD de productos — V1

**Estado:** Implementado (V1.1)  
**Módulo:** `pos-productos`  
**Depende de:** `platform-shell`, `pos-core`  
**Fuente:** regla de negocio de inventario (alta, edición y baja de productos con stock y precios)

## Objective

Formalizar el ciclo completo de un producto en el POS: ingreso inicial con stock,
código único, categoría, precios y margen; consulta y búsqueda; edición controlada;
y baja segura cuando no exista historial de ventas que lo referencie.

**Usuarios:** Administrador y Especial (escritura); Vendedor (solo lectura), según ADR 0003.

**Éxito:** un usuario autorizado registra un producto con stock inicial y precio de venta
correcto, lo encuentra y edita sin romper ventas existentes, y el sistema impide eliminarlo
si tiene historial, sin efectos parciales ni errores 500.

## Alcance funcional

1. **Crear**: categoría existente, descripción, código opcional (autogenerado si falta),
   stock inicial, precio de compra, precio de venta o margen, imagen URL opcional.
2. **Listar/consultar**: inventario ordenado por código, búsqueda por código, descripción
   o categoría.
3. **Editar**: categoría, descripción, código, stock (corrección absoluta), precios,
   margen e imagen; el contador `ventas` nunca se edita desde este módulo.
4. **Eliminar**: baja física solo si el producto no tiene ventas ni detalles de venta
   asociados; en caso contrario `409`.
5. **RBAC**: escritura solo Administrador/Especial; Vendedor consulta. El backend es la
   autoridad, no el ocultamiento de botones.

## Tech Stack

- Java 17, Spring Boot 3.2.x, Spring Web/Data JPA/Security
- PostgreSQL (prod/local) o H2 aislado para pruebas; esquema en `database/schema.sql`
- Angular standalone + Reactive Forms, `CurrencyPipe` es-CO
- JUnit 5, Mockito, MockMvc; Playwright para smoke local

## Commands

```bash
cd backend
mvn clean test
mvn test -Dtest=ProductoServiceTest

cd frontend
npm run build
```

## Project Structure

```text
backend/src/main/java/com/cydmodulares/platform/pos/producto/
  controller/ProductoController.java
  dto/ProductoRequest.java, ProductoResponse.java
  model/Producto.java
  repository/ProductoRepository.java
  service/ProductoService.java
frontend/src/app/features/pos/productos/
  productos.panel.ts|html|scss
frontend/src/app/core/pos/pos.service.ts   # ProductosService
```

## Reglas de negocio

- **RB-P01 — Categoría:** obligatoria y existente; si no existe → `404`.
- **RB-P02 — Descripción:** obligatoria, `trim`, 1–255 caracteres.
- **RB-P03 — Stock:** entero `>= 0`. En creación es el ingreso inicial (valor absoluto).
  En edición es corrección de inventario (valor absoluto). Las ventas solo modifican stock
  a través del módulo de ventas; este CRUD no altera `ventas`.
- **RB-P04 — Precios:** `precioCompra >= 0` y `precioVenta >= 0`, `BigDecimal` escala 2,
  moneda COP. Prohibido usar `float`/`double` para dinero.
- **RB-P05 — Margen:** `0 <= porcentajeMargen <= 1000`, default 40.
  `precioVenta = precioCompra * (1 + margen/100)`, redondeo `HALF_UP` a 2 decimales.
  Si viene `precioVenta` explícito, gana sobre el margen.
- **RB-P06 — Código:** opcional, `trim`, máximo 40, sin espacios internos; se normaliza a
  mayúsculas y se compara sin distinguir mayúsculas. Si falta, se autogenera
  `<idCategoria><NN>` con el siguiente consecutivo libre (mínimo 2 dígitos).
- **RB-P07 — Unicidad y concurrencia:** el código es único. La generación automática
  reintenta ante colisión y, si persiste, responde `409`; nunca `500` por constraint.
- **RB-P08 — Edición:** permite cambiar categoría y código (con validación de unicidad).
  No permite modificar `ventas`, `fechaCreacion` ni el historial.
- **RB-P09 — Modo de precio:** el formulario ofrece dos modos explícitos:
  **por margen** (calcula venta) y **manual** (usa el precio digitado). En edición se carga
  el modo manual con el precio actual para no recalcular en silencio; cambiar a margen
  recalcula al guardar. Si ambos llegan en la petición, gana `precioVenta`.
- **RB-P10 — Baja:** `409` si existe al menos una fila en `detalle_ventas` para el producto
  (ventas confirmadas o anuladas) o si `ventas > 0`. Sin borrado en cascada. `404` si no existe.
- **RB-P11 — Imagen:** URL `http(s)` o ruta relativa, opcional, máximo 255. Sin subida de
  archivos en V1.
- **RB-P12 — Listado:** orden por `codigo` ascendente; búsqueda insensible a mayúsculas por
  código, descripción o nombre de categoría.
- **RB-P13 — RBAC:** `GET` para los tres perfiles; `POST/PUT/DELETE` solo Administrador y
  Especial. No autorizado → `401/403` con `ApiError`.
- **RB-P14 — Respuesta:** DTO, nunca entidad JPA; incluye margen calculado y categoría.

## Contract

### `GET /api/productos`
`200` lista de productos ordenada por código.

### `GET /api/productos/{id}`
`200` producto · `404` inexistente.

### `POST /api/productos`
Request:
```json
{
  "categoriaId": 2,
  "codigo": null,
  "descripcion": "Panel smoke 60x40",
  "imagen": null,
  "stock": 10,
  "precioCompra": 120000,
  "precioVenta": null,
  "porcentajeMargen": 40
}
```
`201` producto creado · `400` validación · `401/403` auth/RBAC · `404` categoría inexistente ·
`409` código duplicado.

### `PUT /api/productos/{id}`
Mismo cuerpo. `200` · `400` · `404` producto/categoría · `409` código duplicado.

### `DELETE /api/productos/{id}`
`204` · `404` · `409` con historial de ventas · `401/403`.

Todos los errores usan `ApiError` (`timestamp`, `status`, `error`, `message`, `path`).

## Frontend

- Pestaña **Productos** del POS; formulario en tarjeta superior y tabla debajo.
- Campos con etiqueta visible: categoría, descripción, código (opcional), stock,
  precio de compra, modo de precio, precio de venta o margen, imagen.
- Selector de modo: **Calcular con margen** / **Precio manual**; el campo inactivo se
  deshabilita y no se envía.
- Validación con mensajes junto al campo y foco en el primer inválido; `aria-live` para
  avisos; `inputmode` numérico/decimal; moneda COP con `CurrencyPipe` es-CO.
- Tabla: código, producto, categoría, stock (alerta si 0), compra, venta, margen, vendidos,
  acciones Editar/Eliminar. Contenedor con `role="region"`, `tabindex="0"` y caption.
- Confirmación de baja indicando que se bloquea si hay ventas; Vendedor ve solo lectura.
- Estados: cargando, vacío ("No hay productos…"), error y aviso de éxito.

## Testing Strategy

- **Unit:** generación de código (sin historial, con huecos, sufijos no numéricos, colisión),
  precedencia precio/margen, redondeo, validaciones, stock negativo.
- **Integration/MockMvc:** CRUD feliz, `404` categoría, `409` código, `409` baja con detalle
  de venta anulada, RBAC por perfil.
- **Frontend:** validación del formulario, modos de precio, foco primer error, estados.
- **Smoke E2E:** crear → buscar → editar → vender → intentar eliminar (bloqueado).

## Boundaries

- **Always:** validar en backend; `BigDecimal`; `@Transactional` en escritura; unicidad de
  código; verificar categoría y referencias antes de borrar; RBAC; DTOs.
- **Ask first:** cambios de esquema (índice funcional de código, columnas nuevas), kardex o
  movimientos de inventario, importación masiva, subida de imágenes, multi-bodega.
- **Never:** borrar con ventas o detalles asociados; stock/precios negativos; editar el
  contador `ventas` desde el CRUD; exponer entidades; confiar en la UI para permisos;
  devolver `500` por código duplicado.

## Brechas respecto al código actual (cerradas en V1.1)

1. **Margen inerte en edición — resuelto 2026-12-07.** Selector explícito de modo
   **Calcular con margen / Precio manual**; en edición se carga manual con el precio actual
   y el margen se deshabilita. Solo se envía el campo del modo activo (RB-P09).
2. **Baja incompleta — resuelto 2026-12-07.** `ProductoService.eliminar` ahora consulta
   `DetalleVentaRepository.existsByProductoId` además de `ventas > 0`, por lo que una venta
   anulada también bloquea la baja con `409` (RB-P10).
3. **Código sin normalizar ni blindar — resuelto 2026-12-07.** Se normaliza a mayúsculas,
   se valida allowlist `[A-Z0-9_-]` (máx. 40) con `400`, y `saveAndFlush` traduce la colisión
   concurrente del unique constraint a `409` en lugar de `500` (RB-P06, RB-P07).
4. **Foco de error — resuelto 2026-12-07.** El formulario enfoca el primer campo inválido
   en el orden de captura.

## Success Criteria

- [x] CRUD base respeta RBAC y validaciones de DTO.
- [x] Código autogenerado secuencial por categoría y único.
- [x] Margen default 40% y cálculo con `BigDecimal`.
- [x] Selector de modo de precio con recálculo explícito en edición.
- [x] Baja bloqueada por historial en `detalle_ventas` con `409` (incluye ventas anuladas).
- [x] Código normalizado, validado y colisión concurrente mapeada a `409`.
- [x] Foco automático en el primer campo inválido del formulario.

## Out of Scope (Deferred)

- Kardex/movimientos de inventario y auditoría por movimiento — V2.
- Lector de código de barras y etiquetas — V2.
- Importación/exportación masiva CSV — V2.
- Subida y recorte de imágenes — V2 (V1 solo URL).
- Multi-bodega y stock por sucursal — V2.
- Órdenes de compra a proveedores — V2.

## Open Questions

- [ ] ¿Adoptar kardex de movimientos en V2? Recomendado para trazabilidad de ajustes de stock.
- [ ] ¿El índice único de código debe ser funcional (`UPPER(codigo)`) o basta normalizar en
  servicio y mantener el unique actual?
- [ ] ¿El código debe llevar prefijo por nombre de categoría en lugar de `idCategoria`?
  Cambiarlo es incompatible con códigos existentes.
- [ ] ¿Los precios se gestionan sin IVA y la factura agrega el impuesto (comportamiento
  actual, ADR 0004) o se espera precio con IVA incluido?

## Referencias

- `SPEC-pos-core.md` — reglas de inventario y ventas.
- ADR 0003 — matriz RBAC.
- ADR 0004 — impuesto configurable persistido por venta.
- ADR 0005 — `detalle_ventas` normalizado.
- OWASP ASVS v4 — validación de entrada y control de acceso (V5, V4).
