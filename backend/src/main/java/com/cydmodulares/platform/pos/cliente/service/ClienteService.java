package com.cydmodulares.platform.pos.cliente.service;

import com.cydmodulares.platform.pos.cliente.dto.ClienteRequest;
import com.cydmodulares.platform.pos.cliente.dto.ClienteResponse;
import com.cydmodulares.platform.pos.cliente.model.Cliente;
import com.cydmodulares.platform.pos.cliente.repository.ClienteRepository;
import com.cydmodulares.platform.pos.venta.repository.VentaRepository;
import com.cydmodulares.platform.shared.error.ConflictException;
import com.cydmodulares.platform.shared.error.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Service
public class ClienteService {

    private final ClienteRepository clienteRepository;
    private final VentaRepository ventaRepository;

    public ClienteService(ClienteRepository clienteRepository, VentaRepository ventaRepository) {
        this.clienteRepository = clienteRepository;
        this.ventaRepository = ventaRepository;
    }

    @Transactional(readOnly = true)
    public List<ClienteResponse> listar(String filtro) {
        String termino = filtro == null ? "" : filtro.trim().toLowerCase();
        return clienteRepository.findAll().stream()
                .filter(cliente -> termino.isEmpty()
                        || cliente.getNombre().toLowerCase().contains(termino)
                        || cliente.getDocumento().toLowerCase().contains(termino)
                        || cliente.getEmail().toLowerCase().contains(termino))
                .sorted(Comparator.comparing(Cliente::getNombre, String.CASE_INSENSITIVE_ORDER))
                .map(ClienteResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ClienteResponse obtener(Long id) {
        return ClienteResponse.from(buscar(id));
    }

    @Transactional
    public ClienteResponse crear(ClienteRequest request) {
        if (clienteRepository.existsByDocumento(request.documento().trim())) {
            throw new ConflictException("Ya existe un cliente con ese documento");
        }

        Cliente cliente = new Cliente();
        aplicarDatos(cliente, request);
        return ClienteResponse.from(clienteRepository.save(cliente));
    }

    @Transactional
    public ClienteResponse actualizar(Long id, ClienteRequest request) {
        Cliente cliente = buscar(id);
        String documento = request.documento().trim();

        clienteRepository.findByDocumento(documento)
                .filter(otro -> !otro.getId().equals(id))
                .ifPresent(otro -> {
                    throw new ConflictException("Ya existe un cliente con ese documento");
                });

        aplicarDatos(cliente, request);
        return ClienteResponse.from(clienteRepository.save(cliente));
    }

    @Transactional
    public void eliminar(Long id) {
        Cliente cliente = buscar(id);
        if (!ventaRepository.findByClienteIdOrderByFechaDesc(id).isEmpty()) {
            throw new ConflictException("No se puede eliminar un cliente con ventas registradas");
        }
        clienteRepository.delete(cliente);
    }

    private void aplicarDatos(Cliente cliente, ClienteRequest request) {
        cliente.setNombre(request.nombre().trim());
        cliente.setDocumento(request.documento().trim());
        cliente.setEmail(request.email().trim().toLowerCase());
        cliente.setTelefono(request.telefono().trim());
        cliente.setDireccion(request.direccion().trim());
        cliente.setFechaNacimiento(request.fechaNacimiento());
    }

    private Cliente buscar(Long id) {
        return clienteRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Cliente no encontrado"));
    }
}
