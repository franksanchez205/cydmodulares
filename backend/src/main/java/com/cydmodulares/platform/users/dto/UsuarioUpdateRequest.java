package com.cydmodulares.platform.users.dto;

import com.cydmodulares.platform.users.model.Perfil;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Actualización de un usuario existente. El identificador {@code usuario} no se
 * modifica: es la identidad usada por el login y por la auditoría. El correo es
 * opcional aquí para permitir registrar uno a cuentas creadas antes de la
 * recuperación por correo.
 */
public record UsuarioUpdateRequest(
        @NotBlank String nombre,
        @Email @Size(max = 150) String email,
        @Size(min = 8, max = 72) String password,
        @NotNull Perfil perfil
) {
}
