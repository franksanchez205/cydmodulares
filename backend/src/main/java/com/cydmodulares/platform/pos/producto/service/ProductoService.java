package com.cydmodulares.platform.pos.producto.service;

import com.cydmodulares.platform.pos.categoria.model.Categoria;
import com.cydmodulares.platform.pos.categoria.repository.CategoriaRepository;
import com.cydmodulares.platform.pos.producto.dto.ProductoRequest;
import com.cydmodulares.platform.pos.producto.dto.ProductoResponse;
import com.cydmodulares.platform.pos.producto.model.Producto;
import com.cydmodulares.platform.pos.producto.repository.ProductoRepository;
import com.cydmodulares.platform.shared.error.ConflictException;
import com.cydmodulares.platform.shared.error.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;

@Service
public class ProductoService {

    private static final BigDecimal MARGEN_DEFAULT = new BigDecimal("40.00");

    private final ProductoRepository productoRepository;
    private final CategoriaRepository categoriaRepository;

    public ProductoService(ProductoRepository productoRepository, CategoriaRepository categoriaRepository) {
        this.productoRepository = productoRepository;
        this.categoriaRepository = categoriaRepository;
    }

    @Transactional(readOnly = true)
    public List<ProductoResponse> listar() {
        return productoRepository.findAll().stream()
                .sorted(Comparator.comparing(Producto::getCodigo))
                .map(ProductoResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProductoResponse obtener(Long id) {
        return ProductoResponse.from(buscar(id));
    }

    @Transactional
    public ProductoResponse crear(ProductoRequest request) {
        Categoria categoria = buscarCategoria(request.categoriaId());

        String codigo = request.codigo() == null ? "" : request.codigo().trim();
        if (codigo.isEmpty()) {
            codigo = generarCodigo(categoria);
        } else if (productoRepository.existsByCodigo(codigo)) {
            throw new ConflictException("El código de producto ya existe");
        }

        Producto producto = new Producto();
        producto.setCategoria(categoria);
        producto.setCodigo(codigo);
        aplicarDatos(producto, request);

        return ProductoResponse.from(productoRepository.save(producto));
    }

    @Transactional
    public ProductoResponse actualizar(Long id, ProductoRequest request) {
        Producto producto = buscar(id);
        Categoria categoria = buscarCategoria(request.categoriaId());

        String codigo = request.codigo() == null ? producto.getCodigo() : request.codigo().trim();
        if (codigo.isEmpty()) {
            codigo = producto.getCodigo();
        }
        if (!codigo.equals(producto.getCodigo()) && productoRepository.existsByCodigo(codigo)) {
            throw new ConflictException("El código de producto ya existe");
        }

        producto.setCategoria(categoria);
        producto.setCodigo(codigo);
        aplicarDatos(producto, request);

        return ProductoResponse.from(productoRepository.save(producto));
    }

    @Transactional
    public void eliminar(Long id) {
        Producto producto = buscar(id);
        if (producto.getVentas() != null && producto.getVentas() > 0) {
            throw new ConflictException("No se puede eliminar un producto con ventas registradas");
        }
        productoRepository.delete(producto);
    }

    /**
     * Código secuencial por categoría: {@code <id_categoria><consecutivo de 2 dígitos>}.
     * Ejemplo: categoría 1 → 101, 102, 103.
     */
    String generarCodigo(Categoria categoria) {
        String prefijo = String.valueOf(categoria.getId());
        int maximo = productoRepository.findByCategoriaIdOrderByCodigoAsc(categoria.getId()).stream()
                .map(Producto::getCodigo)
                .filter(codigo -> codigo != null && codigo.startsWith(prefijo))
                .map(codigo -> codigo.substring(prefijo.length()))
                .filter(sufijo -> sufijo.matches("\\d+"))
                .mapToInt(Integer::parseInt)
                .max()
                .orElse(0);

        String candidato;
        do {
            maximo++;
            candidato = prefijo + String.format("%02d", maximo);
        } while (productoRepository.existsByCodigo(candidato));

        return candidato;
    }

    private void aplicarDatos(Producto producto, ProductoRequest request) {
        producto.setDescripcion(request.descripcion().trim());
        producto.setImagen(request.imagen());
        producto.setStock(request.stock());
        producto.setPrecioCompra(request.precioCompra());
        producto.setPrecioVenta(resolverPrecioVenta(request));
    }

    private BigDecimal resolverPrecioVenta(ProductoRequest request) {
        if (request.precioVenta() != null) {
            return request.precioVenta().setScale(2, RoundingMode.HALF_UP);
        }

        BigDecimal margen = request.porcentajeMargen() == null ? MARGEN_DEFAULT : request.porcentajeMargen();
        return request.precioCompra()
                .multiply(BigDecimal.ONE.add(margen.divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP)))
                .setScale(2, RoundingMode.HALF_UP);
    }

    private Categoria buscarCategoria(Long id) {
        return categoriaRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Categoría no encontrada"));
    }

    private Producto buscar(Long id) {
        return productoRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Producto no encontrado"));
    }
}
