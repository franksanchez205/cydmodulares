package com.cydmodulares.platform.auth.dto;

public record LoginResponse(
        String token,
        String usuario,
        String perfil,
        String nombre
) {
}
