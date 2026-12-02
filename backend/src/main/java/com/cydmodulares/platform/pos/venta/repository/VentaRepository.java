package com.cydmodulares.platform.pos.venta.repository;

import com.cydmodulares.platform.pos.venta.model.Venta;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface VentaRepository extends JpaRepository<Venta, Long> {

    Optional<Venta> findTopByOrderByCodigoDesc();

    boolean existsByCodigo(Long codigo);

    List<Venta> findByClienteIdOrderByFechaDesc(Long clienteId);

    List<Venta> findAllByOrderByFechaDesc();

    List<Venta> findByFechaBetweenOrderByFechaDesc(LocalDateTime desde, LocalDateTime hasta);
}
