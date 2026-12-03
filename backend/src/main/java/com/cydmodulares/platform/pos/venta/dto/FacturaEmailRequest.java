package com.cydmodulares.platform.pos.venta.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record FacturaEmailRequest(
        @NotBlank @Email @Size(max = 150) String to,
        @NotBlank @Size(max = 150) String toName,
        @Size(max = 2000) String message
) {
}
