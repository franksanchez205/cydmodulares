package com.cydmodulares.platform.pos.producto.repository;

import com.cydmodulares.platform.pos.producto.model.Producto;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProductoRepository extends JpaRepository<Producto, Long> {

    Optional<Producto> findByCodigo(String codigo);

    boolean existsByCodigo(String codigo);

    boolean existsByCategoriaId(Long categoriaId);

    long countByCategoriaId(Long categoriaId);

    List<Producto> findByCategoriaIdOrderByCodigoAsc(Long categoriaId);

    Optional<Producto> findTopByCategoriaIdAndCodigoStartingWithOrderByCodigoDesc(Long categoriaId, String prefijo);
}
