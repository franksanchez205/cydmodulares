package com.cydmodulares.platform.pos.venta.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record VentaItemRequest(
        @NotNull Long productoId,
        @NotNull @Min(1) Integer cantidad
) {
}
