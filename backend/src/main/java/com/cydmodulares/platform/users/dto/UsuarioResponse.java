package com.cydmodulares.platform.users.dto;

import com.cydmodulares.platform.users.model.Usuario;

import java.time.LocalDateTime;

/**
 * Representación pública de un usuario. Nunca incluye el hash de la contraseña.
 */
public record UsuarioResponse(
        Long id,
        String nombre,
        String usuario,
        String email,
        String perfil,
        Integer estado,
        String foto,
        LocalDateTime ultimoLogin,
        LocalDateTime fechaCreacion
) {

    public static UsuarioResponse from(Usuario usuario) {
        return new UsuarioResponse(
                usuario.getId(),
                usuario.getNombre(),
                usuario.getUsuario(),
                usuario.getEmail(),
                usuario.getPerfil().name(),
                usuario.getEstado(),
                usuario.getFoto(),
                usuario.getUltimoLogin(),
                usuario.getFechaCreacion()
        );
    }
}
