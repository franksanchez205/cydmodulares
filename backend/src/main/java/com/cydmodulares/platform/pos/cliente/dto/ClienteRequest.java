package com.cydmodulares.platform.pos.cliente.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record ClienteRequest(
        @NotBlank @Size(max = 120) String nombre,
        @NotBlank @Size(max = 40) String documento,
        @NotBlank @Email @Size(max = 150) String email,
        @NotBlank @Size(max = 30) String telefono,
        @NotBlank @Size(max = 255) String direccion,
        @NotNull @Past LocalDate fechaNacimiento
) {
}
