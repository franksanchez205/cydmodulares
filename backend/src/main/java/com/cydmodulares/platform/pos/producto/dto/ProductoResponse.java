package com.cydmodulares.platform.pos.producto.dto;

import com.cydmodulares.platform.pos.producto.model.Producto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

public record ProductoResponse(
        Long id,
        String codigo,
        String descripcion,
        String imagen,
        Integer stock,
        BigDecimal precioCompra,
        BigDecimal precioVenta,
        BigDecimal margen,
        Integer ventas,
        Long categoriaId,
        String categoria,
        LocalDateTime fechaCreacion
) {

    public static ProductoResponse from(Producto producto) {
        return new ProductoResponse(
                producto.getId(),
                producto.getCodigo(),
                producto.getDescripcion(),
                producto.getImagen(),
                producto.getStock(),
                producto.getPrecioCompra(),
                producto.getPrecioVenta(),
                calcularMargen(producto.getPrecioCompra(), producto.getPrecioVenta()),
                producto.getVentas(),
                producto.getCategoria().getId(),
                producto.getCategoria().getNombre(),
                producto.getFechaCreacion()
        );
    }

    private static BigDecimal calcularMargen(BigDecimal compra, BigDecimal venta) {
        if (compra == null || venta == null || compra.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }
        return venta.subtract(compra)
                .multiply(BigDecimal.valueOf(100))
                .divide(compra, 2, RoundingMode.HALF_UP);
    }
}
