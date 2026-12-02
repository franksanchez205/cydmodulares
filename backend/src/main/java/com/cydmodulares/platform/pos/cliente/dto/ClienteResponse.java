package com.cydmodulares.platform.pos.cliente.dto;

import com.cydmodulares.platform.pos.cliente.model.Cliente;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record ClienteResponse(
        Long id,
        String nombre,
        String documento,
        String email,
        String telefono,
        String direccion,
        LocalDate fechaNacimiento,
        Integer compras,
        LocalDateTime ultimaCompra,
        LocalDateTime fechaCreacion
) {

    public static ClienteResponse from(Cliente cliente) {
        return new ClienteResponse(
                cliente.getId(),
                cliente.getNombre(),
                cliente.getDocumento(),
                cliente.getEmail(),
                cliente.getTelefono(),
                cliente.getDireccion(),
                cliente.getFechaNacimiento(),
                cliente.getCompras(),
                cliente.getUltimaCompra(),
                cliente.getFechaCreacion()
        );
    }
}
