package com.cydmodulares.platform.pos.categoria.service;

import com.cydmodulares.platform.pos.categoria.dto.CategoriaRequest;
import com.cydmodulares.platform.pos.categoria.dto.CategoriaResponse;
import com.cydmodulares.platform.pos.categoria.model.Categoria;
import com.cydmodulares.platform.pos.categoria.repository.CategoriaRepository;
import com.cydmodulares.platform.pos.producto.repository.ProductoRepository;
import com.cydmodulares.platform.shared.error.ConflictException;
import com.cydmodulares.platform.shared.error.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CategoriaService {

    private final CategoriaRepository categoriaRepository;
    private final ProductoRepository productoRepository;

    public CategoriaService(CategoriaRepository categoriaRepository, ProductoRepository productoRepository) {
        this.categoriaRepository = categoriaRepository;
        this.productoRepository = productoRepository;
    }

    @Transactional(readOnly = true)
    public List<CategoriaResponse> listar() {
        return categoriaRepository.findAll().stream()
                .map(categoria -> CategoriaResponse.from(categoria, productoRepository.countByCategoriaId(categoria.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public CategoriaResponse obtener(Long id) {
        return aRespuesta(buscar(id));
    }

    @Transactional
    public CategoriaResponse crear(CategoriaRequest request) {
        String nombre = request.nombre().trim();
        if (categoriaRepository.existsByNombreIgnoreCase(nombre)) {
            throw new ConflictException("La categoría ya existe");
        }

        return aRespuesta(categoriaRepository.save(new Categoria(nombre)));
    }

    @Transactional
    public CategoriaResponse actualizar(Long id, CategoriaRequest request) {
        Categoria categoria = buscar(id);
        String nombre = request.nombre().trim();

        categoriaRepository.findByNombreIgnoreCase(nombre)
                .filter(otra -> !otra.getId().equals(id))
                .ifPresent(otra -> {
                    throw new ConflictException("La categoría ya existe");
                });

        categoria.setNombre(nombre);
        return aRespuesta(categoriaRepository.save(categoria));
    }

    @Transactional
    public void eliminar(Long id) {
        Categoria categoria = buscar(id);
        if (productoRepository.existsByCategoriaId(id)) {
            throw new ConflictException("No se puede eliminar una categoría con productos");
        }
        categoriaRepository.delete(categoria);
    }

    private CategoriaResponse aRespuesta(Categoria categoria) {
        return CategoriaResponse.from(categoria, productoRepository.countByCategoriaId(categoria.getId()));
    }

    private Categoria buscar(Long id) {
        return categoriaRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Categoría no encontrada"));
    }
}
