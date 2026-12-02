package com.cydmodulares.platform.pos.venta.dto;

import com.cydmodulares.platform.pos.venta.model.EstadoVenta;
import com.cydmodulares.platform.pos.venta.model.Venta;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record VentaResponse(
        Long id,
        Long codigo,
        Long clienteId,
        String cliente,
        String documento,
        Long vendedorId,
        String vendedor,
        BigDecimal porcentajeImpuesto,
        BigDecimal neto,
        BigDecimal impuesto,
        BigDecimal total,
        String metodoPago,
        EstadoVenta estado,
        LocalDateTime fecha,
        List<DetalleVentaResponse> detalles
) {

    public static VentaResponse from(Venta venta) {
        return new VentaResponse(
                venta.getId(),
                venta.getCodigo(),
                venta.getCliente().getId(),
                venta.getCliente().getNombre(),
                venta.getCliente().getDocumento(),
                venta.getVendedor().getId(),
                venta.getVendedor().getNombre(),
                venta.getPorcentajeImpuesto(),
                venta.getNeto(),
                venta.getImpuesto(),
                venta.getTotal(),
                venta.getMetodoPago(),
                venta.getEstado(),
                venta.getFecha(),
                venta.getDetalles().stream().map(DetalleVentaResponse::from).toList()
        );
    }
}
