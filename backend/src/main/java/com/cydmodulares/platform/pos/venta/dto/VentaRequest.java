package com.cydmodulares.platform.pos.venta.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record VentaRequest(
        @NotNull Long clienteId,
        @NotBlank @Size(max = 40) String metodoPago,
        @NotEmpty List<@Valid VentaItemRequest> items
) {
}
