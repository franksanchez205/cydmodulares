package com.cydmodulares.platform.pos.venta.repository;

import com.cydmodulares.platform.pos.venta.model.DetalleVenta;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DetalleVentaRepository extends JpaRepository<DetalleVenta, Long> {

    boolean existsByProductoId(Long productoId);
}
