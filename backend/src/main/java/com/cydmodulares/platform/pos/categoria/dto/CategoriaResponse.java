package com.cydmodulares.platform.pos.categoria.dto;

import com.cydmodulares.platform.pos.categoria.model.Categoria;

import java.time.LocalDateTime;

public record CategoriaResponse(
        Long id,
        String nombre,
        long productos,
        LocalDateTime fechaCreacion
) {

    public static CategoriaResponse from(Categoria categoria, long productos) {
        return new CategoriaResponse(
                categoria.getId(),
                categoria.getNombre(),
                productos,
                categoria.getFechaCreacion()
        );
    }
}
