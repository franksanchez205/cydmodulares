package com.cydmodulares.platform.pos.producto.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Si {@code precioVenta} viene informado, se usa tal cual. Si viene vacío, se calcula
 * con {@code porcentajeMargen} (40% por defecto según la constitución del proyecto).
 * Si ambos vienen, gana el precio explícito.
 */
public record ProductoRequest(
        @NotNull Long categoriaId,
        @Size(max = 40) String codigo,
        @NotBlank @Size(max = 255) String descripcion,
        @Size(max = 255) String imagen,
        @NotNull @Min(0) Integer stock,
        @NotNull @DecimalMin("0.00") BigDecimal precioCompra,
        @DecimalMin("0.00") BigDecimal precioVenta,
        @DecimalMin("0.00") @DecimalMax("1000.00") BigDecimal porcentajeMargen
) {
}
