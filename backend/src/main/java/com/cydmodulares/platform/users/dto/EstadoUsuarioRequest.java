package com.cydmodulares.platform.users.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record EstadoUsuarioRequest(
        @NotNull @Min(0) @Max(1) Integer estado
) {
}
