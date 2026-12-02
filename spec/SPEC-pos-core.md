# Spec: POS Core — V1

**Estado:** Draft para revisión humana  
**Módulo:** `pos-core`  
**Depende de:** `platform-shell`  
**Fuente:** `constitucion.md`

## Objective

Implementar el núcleo POS de CYD Modulares: gestión de categorías, productos, clientes y ventas transaccionales con control de inventario, cálculo financiero y factura PDF.

**Usuarios:** Administrador, Especial, Vendedor, con permisos definidos por RBAC.

**Éxito:** se puede operar el ciclo comercial completo con consistencia transaccional y trazabilidad.

## Tech Stack

- Java 17, Spring Boot 3.2.x, Spring Web/Data JPA/Security
- MySQL InnoDB utf8mb4
- PDF: librería a definir en ADR (ej. OpenPDF/iText-compatible) — **Ask first**.
- Pruebas: JUnit 5, Mockito, MockMvc.

## Commands

```bash
cd backend
mvn clean test
mvn test -Dtest=*Venta*Test
```

## Project Structure

```text
backend/src/main/java/com/cydmodulares/platform/pos/
  category/
  product/
  customer/
  sale/
  invoice/
  shared/        # mapeos, validadores de dominio POS
database/
  schema.sql
  migrations/
```

## Code Style

```java
@Service
class SaleService {
  @Transactional
  public SaleResponse create(CreateSaleRequest request, AuthUser seller) {
    // validar stock, calcular neto/impuesto/total, persistir venta,
    // actualizar stock/producto.ventas/cliente.compras en la misma transacción
  }
}
```

Reglas: cálculos monetarios con `BigDecimal`; validaciones en servicio; DTOs request/response; códigos HTTP estándar.

## Testing Strategy

- **Unit:** cálculo neto/impuesto/total, generación de código, validación stock, margen.
- **Integration:** crear/editar/anular venta verifica stock, ventas producto, compras cliente.
- **Security:** RBAC por endpoint según matriz.
- **PDF:** prueba de generación con datos mínimos válidos.

## Boundaries

- **Always:** `@Transactional` en ventas/edición/anulación; validar stock; no vender stock 0; usar `BigDecimal`; RBAC en backend.
- **Ask first:** normalizar `ventas.productos` a `detalle_ventas`, cambiar fórmula fiscal/impuesto, agregar campos fiscales, elegir librería PDF.
- **Never:** actualizar stock/clientes fuera de transacción, exponer password, eliminar categoría con productos, permitir códigos de producto duplicados.

## Business Rules (invariantes)

### Usuarios/RBAC
- Perfiles: Administrador, Especial, Vendedor.
- Matriz de `constitucion.md` sección 4 se aplica íntegra.

### Categorías/Productos
- Categoría nombre obligatorio y único; no eliminar si tiene productos (`409`).
- Producto requiere categoría existente.
- Código único; si falta, autogenerar secuencial por categoría (`<id_categoria>01`, luego max+1).
- `stock`, `precio_compra`, `precio_venta >= 0`.
- Margen default 40%: `precio_venta = precio_compra * (1 + porcentaje/100)`.
- `ventas` inicia en 0 e incrementa por unidades vendidas.

### Clientes
- Campos obligatorios: nombre, documento, email, teléfono, dirección, fecha_nacimiento.
- `compras` inicia en 0; venta incrementa compras y actualiza `ultima_compra`.

### Ventas
- Código secuencial inicia en `10001`.
- Requiere cliente existente y vendedor autenticado.
- Prohibido vender sin stock o sobre stock.
- Confirmar: descuenta stock, suma `producto.ventas`, incrementa `cliente.compras`, actualiza `cliente.ultima_compra`.
- Editar/anular: revertir impacto previo antes de aplicar nuevo estado.
- `neto = Σ(precio_unitario*cantidad)`, `impuesto` sobre neto, `total = neto + impuesto`.
- Métodos de pago: `Efectivo`, `TC-<codigo>`, `TD-<codigo>` (extensible por validación).
- Factura PDF con datos comercio: CYD Modulares, NIT `901290432-1`, Armenia.

## Success Criteria

- [ ] CRUD categorías/productos/clientes respeta RBAC y validaciones.
- [ ] Código de producto autogenerado es único y secuencial por categoría.
- [ ] Venta crea registro, actualiza stock/ventas/compras en una sola transacción.
- [ ] Venta rechaza stock insuficiente con `400/409` definido y sin efectos parciales.
- [ ] Edición/anulación de venta revierte y reaplica impacto correctamente.
- [ ] Factura PDF se genera para venta existente con detalle y totales.
- [ ] `mvn test` cubre reglas críticas de venta e inventario.

## Out of Scope (Deferred)

- Reportes avanzados/dashboard — `SPEC-pos-reporting.md` / V2.
- Normalización a `detalle_ventas` — evaluar en V1.1 si el esquema lo permite.
- Integración email factura automática — integración cruzada tras `email-panel`.

## Open Questions

- [x] Impuesto configurable por configuración del sistema; la venta persiste el impuesto aplicado (ADR 0004, 2026-12-02).
- [x] `detalle_ventas` normalizado en V1 (ADR 0005, 2026-12-02).
- [x] Factura PDF V1 interna/no fiscal electrónica, con formato base de constitución y numeración secuencial (ADR 0006, 2026-12-02). Campos fiscales DIAN/legales adicionales: Ask first.