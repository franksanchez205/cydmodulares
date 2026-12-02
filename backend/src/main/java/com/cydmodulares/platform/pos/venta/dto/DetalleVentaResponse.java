package com.cydmodulares.platform.pos.venta.dto;

import com.cydmodulares.platform.pos.venta.model.DetalleVenta;

import java.math.BigDecimal;

public record DetalleVentaResponse(
        Long productoId,
        String codigo,
        String descripcion,
        Integer cantidad,
        BigDecimal precioUnitario,
        BigDecimal subtotal
) {

    public static DetalleVentaResponse from(DetalleVenta detalle) {
        return new DetalleVentaResponse(
                detalle.getProducto().getId(),
                detalle.getProducto().getCodigo(),
                detalle.getProducto().getDescripcion(),
                detalle.getCantidad(),
                detalle.getPrecioUnitario(),
                detalle.getSubtotal()
        );
    }
}
