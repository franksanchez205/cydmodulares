package com.cydmodulares.platform.pos.venta.service;

import com.cydmodulares.platform.pos.cliente.model.Cliente;
import com.cydmodulares.platform.pos.cliente.repository.ClienteRepository;
import com.cydmodulares.platform.pos.producto.model.Producto;
import com.cydmodulares.platform.pos.producto.repository.ProductoRepository;
import com.cydmodulares.platform.pos.venta.dto.VentaItemRequest;
import com.cydmodulares.platform.pos.venta.dto.VentaRequest;
import com.cydmodulares.platform.pos.venta.dto.VentaResponse;
import com.cydmodulares.platform.pos.venta.model.DetalleVenta;
import com.cydmodulares.platform.pos.venta.model.EstadoVenta;
import com.cydmodulares.platform.pos.venta.model.Venta;
import com.cydmodulares.platform.pos.venta.repository.VentaRepository;
import com.cydmodulares.platform.shared.error.BadRequestException;
import com.cydmodulares.platform.shared.error.ConflictException;
import com.cydmodulares.platform.shared.error.NotFoundException;
import com.cydmodulares.platform.users.model.Usuario;
import com.cydmodulares.platform.users.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class VentaService {

    private static final long CODIGO_INICIAL = 10001L;

    private final VentaRepository ventaRepository;
    private final ClienteRepository clienteRepository;
    private final ProductoRepository productoRepository;
    private final UsuarioRepository usuarioRepository;
    private final BigDecimal porcentajeImpuesto;

    public VentaService(
            VentaRepository ventaRepository,
            ClienteRepository clienteRepository,
            ProductoRepository productoRepository,
            UsuarioRepository usuarioRepository,
            @Value("${app.pos.impuesto-porcentaje:19}") BigDecimal porcentajeImpuesto
    ) {
        this.ventaRepository = ventaRepository;
        this.clienteRepository = clienteRepository;
        this.productoRepository = productoRepository;
        this.usuarioRepository = usuarioRepository;
        this.porcentajeImpuesto = porcentajeImpuesto;
    }

    @Transactional(readOnly = true)
    public List<VentaResponse> listar(LocalDate fechaInicial, LocalDate fechaFinal) {
        List<Venta> ventas;
        if (fechaInicial != null && fechaFinal != null) {
            if (fechaInicial.isAfter(fechaFinal)) {
                throw new BadRequestException("La fecha inicial no puede ser posterior a la final");
            }
            ventas = ventaRepository.findByFechaBetweenOrderByFechaDesc(
                    fechaInicial.atStartOfDay(),
                    fechaFinal.atTime(LocalTime.MAX)
            );
        } else {
            ventas = ventaRepository.findAllByOrderByFechaDesc();
        }
        return ventas.stream().map(VentaResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public VentaResponse obtener(Long id) {
        return VentaResponse.from(buscar(id));
    }

    @Transactional
    public VentaResponse crear(VentaRequest request) {
        Cliente cliente = buscarCliente(request.clienteId());
        Usuario vendedor = usuarioAutenticado();

        Venta venta = new Venta();
        venta.setCodigo(siguienteCodigo());
        venta.setFecha(LocalDateTime.now());
        venta.setCliente(cliente);
        venta.setVendedor(vendedor);
        venta.setMetodoPago(request.metodoPago().trim());

        aplicarItems(venta, request.items());
        venta.calcularTotales(porcentajeImpuesto);
        aplicarImpacto(venta);

        return VentaResponse.from(ventaRepository.save(venta));
    }

    @Transactional
    public VentaResponse actualizar(Long id, VentaRequest request) {
        Venta venta = buscar(id);
        if (venta.getEstado() == EstadoVenta.ANULADA) {
            throw new ConflictException("Una venta anulada no puede editarse");
        }

        revertirImpacto(venta);

        Cliente cliente = buscarCliente(request.clienteId());
        venta.setCliente(cliente);
        venta.setMetodoPago(request.metodoPago().trim());

        venta.getDetalles().clear();
        aplicarItems(venta, request.items());
        venta.calcularTotales(porcentajeImpuesto);
        aplicarImpacto(venta);

        return VentaResponse.from(ventaRepository.save(venta));
    }

    @Transactional
    public VentaResponse anular(Long id) {
        Venta venta = buscar(id);
        if (venta.getEstado() == EstadoVenta.ANULADA) {
            throw new ConflictException("La venta ya está anulada");
        }

        revertirImpacto(venta);
        venta.setEstado(EstadoVenta.ANULADA);

        return VentaResponse.from(ventaRepository.save(venta));
    }

    private void aplicarItems(Venta venta, List<VentaItemRequest> items) {
        Map<Long, Integer> cantidades = new LinkedHashMap<>();
        for (VentaItemRequest item : items) {
            cantidades.merge(item.productoId(), item.cantidad(), Integer::sum);
        }

        for (Map.Entry<Long, Integer> entrada : cantidades.entrySet()) {
            Producto producto = productoRepository.findById(entrada.getKey())
                    .orElseThrow(() -> new NotFoundException("Producto no encontrado: " + entrada.getKey()));
            int cantidad = entrada.getValue();
            if (!producto.hayStock(cantidad)) {
                throw new BadRequestException(
                        "Stock insuficiente para el producto " + producto.getCodigo()
                                + " (disponible: " + producto.getStock() + ")");
            }
            venta.agregarDetalle(new DetalleVenta(producto, cantidad, producto.getPrecioVenta()));
        }
    }

    private void aplicarImpacto(Venta venta) {
        for (DetalleVenta detalle : venta.getDetalles()) {
            detalle.getProducto().descontarStock(detalle.getCantidad());
        }
        venta.getCliente().registrarCompra(venta.unidadesTotales(), venta.getFecha());
    }

    private void revertirImpacto(Venta venta) {
        for (DetalleVenta detalle : venta.getDetalles()) {
            detalle.getProducto().reponerStock(detalle.getCantidad());
        }
        venta.getCliente().revertirCompra(venta.unidadesTotales());
    }

    private long siguienteCodigo() {
        return ventaRepository.findTopByOrderByCodigoDesc()
                .map(venta -> venta.getCodigo() + 1)
                .orElse(CODIGO_INICIAL);
    }

    private Cliente buscarCliente(Long id) {
        return clienteRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Cliente no encontrado"));
    }

    private Venta buscar(Long id) {
        return ventaRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Venta no encontrada"));
    }

    private Usuario usuarioAutenticado() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication.getName() == null) {
            throw new BadRequestException("No hay un usuario autenticado en la sesión");
        }
        return usuarioRepository.findByUsuario(authentication.getName())
                .orElseThrow(() -> new NotFoundException("Usuario autenticado no encontrado"));
    }
}
