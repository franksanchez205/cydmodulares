package com.cydmodulares.platform.ai.crew;

import com.cydmodulares.platform.pos.categoria.model.Categoria;
import com.cydmodulares.platform.pos.cliente.model.Cliente;
import com.cydmodulares.platform.pos.producto.model.Producto;
import com.cydmodulares.platform.pos.producto.repository.ProductoRepository;
import com.cydmodulares.platform.pos.venta.model.DetalleVenta;
import com.cydmodulares.platform.pos.venta.model.EstadoVenta;
import com.cydmodulares.platform.pos.venta.model.Venta;
import com.cydmodulares.platform.pos.venta.repository.VentaRepository;
import com.cydmodulares.platform.shared.error.BadRequestException;
import com.cydmodulares.platform.users.model.Perfil;
import com.cydmodulares.platform.users.model.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ResumenOperativoServiceTest {

    @Mock VentaRepository ventaRepository;
    @Mock ProductoRepository productoRepository;

    ResumenOperativoService service;

    @BeforeEach
    void setUp() {
        service = new ResumenOperativoService(ventaRepository, productoRepository, new BigDecimal("19"));
    }

    @Test
    void construyeSnapshotAgregadoSinDatosPersonales() {
        Categoria cocinas = new Categoria("Cocinas");
        Producto producto201 = producto("201", cocinas, "300000", "425000", 8, 4);
        Producto producto202 = producto("202", cocinas, "230000", "320000", 2, 3);

        Cliente cliente1 = cliente(1L);
        Cliente cliente2 = cliente(2L);
        Usuario vendedorA = usuario("vendedor_a");
        Usuario vendedorB = usuario("vendedor_b");

        Venta venta1 = venta(10021L, cliente1, vendedorA, LocalDateTime.of(2026, 11, 3, 10, 0));
        venta1.agregarDetalle(new DetalleVenta(producto201, 2, new BigDecimal("425000")));
        venta1.agregarDetalle(new DetalleVenta(producto202, 1, new BigDecimal("320000")));
        venta1.calcularTotales(new BigDecimal("19"));

        Venta venta2 = venta(10022L, cliente1, vendedorA, LocalDateTime.of(2026, 11, 12, 15, 30));
        venta2.agregarDetalle(new DetalleVenta(producto202, 3, new BigDecimal("320000")));
        venta2.calcularTotales(new BigDecimal("19"));

        Venta anulada = venta(10023L, cliente2, vendedorB, LocalDateTime.of(2026, 11, 20, 9, 0));
        anulada.agregarDetalle(new DetalleVenta(producto201, 1, new BigDecimal("425000")));
        anulada.calcularTotales(new BigDecimal("19"));
        anulada.setEstado(EstadoVenta.ANULADA);

        when(ventaRepository.findByFechaBetweenOrderByFechaDesc(any(), any()))
                .thenReturn(List.of(venta2, venta1, anulada));
        when(productoRepository.findAll()).thenReturn(List.of(producto201, producto202));

        ResumenEjecutivoCrew.DatosOperativos datos =
                service.cargar(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30));

        assertThat(datos.periodo()).isEqualTo("2026-11-01 a 2026-11-30");
        assertThat(datos.tasaImpuestoPct()).isEqualByComparingTo("19");
        assertThat(datos.ventas()).hasSize(2);
        assertThat(datos.ventas()).allSatisfy(venta ->
                assertThat(venta.vendedor()).isEqualTo("vendedor_1"));
        assertThat(datos.ventas().get(0).tasaImpuestoPct()).isEqualByComparingTo("19");
        assertThat(datos.clientesActivos()).isEqualTo(1);
        assertThat(datos.clientesRecurrentes()).isEqualTo(1);
        assertThat(datos.unidadesCompradas()).isEqualTo(6);
        assertThat(datos.productos()).hasSize(2);
        assertThat(datos.productos().get(0).categoria()).isEqualTo("Cocinas");
    }

    @Test
    void rechazaRangoDeFechasInvalido() {
        assertThatThrownBy(() -> service.cargar(
                LocalDate.of(2026, 11, 30), LocalDate.of(2026, 11, 1)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("fechas");
    }

    private Producto producto(
            String codigo,
            Categoria categoria,
            String precioCompra,
            String precioVenta,
            int stock,
            int ventas
    ) {
        Producto producto = new Producto();
        producto.setCodigo(codigo);
        producto.setDescripcion("Producto " + codigo);
        producto.setCategoria(categoria);
        producto.setPrecioCompra(new BigDecimal(precioCompra));
        producto.setPrecioVenta(new BigDecimal(precioVenta));
        producto.setStock(stock);
        producto.setVentas(ventas);
        return producto;
    }

    private Cliente cliente(Long id) {
        Cliente cliente = new Cliente();
        cliente.setId(id);
        cliente.setNombre("Cliente " + id);
        cliente.setDocumento("DOC-" + id);
        return cliente;
    }

    private Usuario usuario(String nombre) {
        Usuario usuario = new Usuario();
        usuario.setUsuario(nombre);
        usuario.setNombre(nombre);
        usuario.setPerfil(Perfil.VENDEDOR);
        usuario.setEstado(1);
        return usuario;
    }

    private Venta venta(Long codigo, Cliente cliente, Usuario vendedor, LocalDateTime fecha) {
        Venta venta = new Venta();
        venta.setCodigo(codigo);
        venta.setCliente(cliente);
        venta.setVendedor(vendedor);
        venta.setMetodoPago("Efectivo");
        venta.setFecha(fecha);
        venta.setEstado(EstadoVenta.CONFIRMADA);
        return venta;
    }
}
