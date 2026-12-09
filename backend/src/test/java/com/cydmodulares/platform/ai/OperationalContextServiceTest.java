package com.cydmodulares.platform.ai;

import com.cydmodulares.platform.ai.service.OperationalContextService;
import com.cydmodulares.platform.email.model.EmailLog;
import com.cydmodulares.platform.email.repository.EmailLogRepository;
import com.cydmodulares.platform.pos.cliente.model.Cliente;
import com.cydmodulares.platform.pos.cliente.repository.ClienteRepository;
import com.cydmodulares.platform.pos.producto.model.Producto;
import com.cydmodulares.platform.pos.producto.repository.ProductoRepository;
import com.cydmodulares.platform.pos.venta.model.DetalleVenta;
import com.cydmodulares.platform.pos.venta.model.EstadoVenta;
import com.cydmodulares.platform.pos.venta.model.Venta;
import com.cydmodulares.platform.pos.venta.repository.VentaRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OperationalContextServiceTest {

    private final ProductoRepository productos = mock(ProductoRepository.class);
    private final VentaRepository ventas = mock(VentaRepository.class);
    private final ClienteRepository clientes = mock(ClienteRepository.class);
    private final EmailLogRepository correos = mock(EmailLogRepository.class);
    private final OperationalContextService service =
            new OperationalContextService(productos, ventas, clientes, correos);

    OperationalContextServiceTest() {
        when(productos.findAll()).thenReturn(List.of());
        when(ventas.findAll()).thenReturn(List.of());
        when(clientes.findAll()).thenReturn(List.of());
        when(correos.findAll()).thenReturn(List.of());
    }

    @Test
    void informeDeVentasAplicaLasReglasDelPos() {
        Producto producto = producto("A-1", "Mesa modular", 10, "100", "140", 3);
        Cliente cliente = cliente(1L, "Ana", 3);
        when(ventas.findAll()).thenReturn(List.of(
                venta(cliente, "Efectivo", EstadoVenta.CONFIRMADA,
                        "280", "53.20", "333.20", LocalDateTime.now(), producto, 2, "140"),
                venta(cliente, "EFECTIVO", EstadoVenta.CONFIRMADA,
                        "140", "26.60", "166.60", LocalDateTime.now().minusDays(1), producto, 1, "140"),
                venta(cliente, "Tarjeta", EstadoVenta.ANULADA,
                        "140", "26.60", "166.60", LocalDateTime.now(), producto, 1, "140")
        ));

        var informe = service.informe("ADMINISTRADOR", "¿cuántas ventas hay?");

        assertThat(informe.aplica()).isTrue();
        assertThat(informe.texto())
                .contains("Informe de ventas")
                .contains("Ventas registradas: 3")
                .contains("2 confirmadas, 1 anuladas")
                .contains("33,33 % de anulación")
                .contains("Unidades vendidas: 3")
                .contains("ticket promedio: 249,90")
                .contains("Neto: 420,00")
                .contains("IVA: 79,80")
                .contains("total: 499,80")
                .contains("A-1")
                .containsIgnoringCase("efectivo (2 ventas")
                .contains("Regla aplicada: solo las ventas CONFIRMADA suman")
                .doesNotContain("Tarjeta");
    }

    @Test
    void informeDeInventarioUsaMargenSobreCostoYStockBajo() {
        when(productos.findAll()).thenReturn(List.of(
                producto("A-1", "Mesa modular", 2, "100", "140", 5),
                producto("B-1", "Closet", 10, "1000", "1200", 0)
        ));

        var informe = service.informe("ADMINISTRADOR", "informe de inventario");

        assertThat(informe.aplica()).isTrue();
        assertThat(informe.texto())
                .contains("Informe de inventario")
                .contains("SKUs: 2")
                .contains("unidades en stock: 12")
                .contains("Valor a costo: 10.200,00")
                .contains("Valor a venta: 12.280,00")
                .contains("margen potencial: 2.080,00")
                .contains("20,39 % sobre costo")
                .contains("Stock bajo (≤3): A-1 (2)")
                .contains("margen 40,00 %")
                .contains("margen 20,00 %")
                .contains("Más vendido (unidades acumuladas): A-1")
                .contains("1 SKU(s) sin unidades vendidas acumuladas")
                .contains("Reponer con prioridad: A-1");
    }

    @Test
    void informeDeClientesExponeCarteraSoloAlAdministrador() {
        Cliente ana = cliente(1L, "Ana", 5);
        Cliente luis = cliente(2L, "Luis", 2);
        when(clientes.findAll()).thenReturn(List.of(ana, luis));
        when(ventas.findAll()).thenReturn(List.of(
                venta(ana, "Efectivo", EstadoVenta.CONFIRMADA,
                        "840.34", "159.66", "1000", LocalDateTime.now(),
                        producto("A-1", "Mesa", 10, "100", "140", 3), 3, "140"),
                venta(luis, "Efectivo", EstadoVenta.CONFIRMADA,
                        "420.17", "79.83", "500", LocalDateTime.now(),
                        producto("A-1", "Mesa", 10, "100", "140", 3), 2, "140")
        ));

        var admin = service.informe("ADMINISTRADOR", "¿cuántos clientes tenemos?");

        assertThat(admin.aplica()).isTrue();
        assertThat(admin.texto())
                .contains("Clientes registrados: 2")
                .contains("Mayor cliente: Ana")
                .contains("unidades vendidas en el período: 3")
                .contains("Ingreso confirmado: 1.500,00")
                .contains("la ficha cuenta unidades, no tickets");

        var vendedor = service.informe("VENDEDOR", "¿cuántos clientes tenemos?");

        assertThat(vendedor.aplica()).isTrue();
        assertThat(vendedor.texto())
                .contains("no autoriza clientes")
                .doesNotContain("Ana")
                .doesNotContain("Clientes registrados:");
    }

    @Test
    void informeDeCorreosCuentaFallosYCausaPrincipal() {
        when(correos.findAll()).thenReturn(List.of(
                EmailLog.fallido("ana@example.com", "Ana", "Restablece tu contraseña",
                        "SendGrid no está configurado", "recuperacion"),
                EmailLog.enviado("luis@example.com", "Luis", "Factura de venta",
                        "provider-1", "venta")
        ));

        var admin = service.informe("ADMINISTRADOR", "estado de los correos");

        assertThat(admin.aplica()).isTrue();
        assertThat(admin.texto())
                .contains("Correos registrados: 2")
                .contains("enviados: 1")
                .contains("fallidos: 1")
                .contains("50,00 % de fallo")
                .contains("Tasa de entrega: 50,00 %")
                .contains("SendGrid no está configurado (1)")
                .doesNotContain("ana@example.com");

        var vendedor = service.informe("VENDEDOR", "estado de los correos");

        assertThat(vendedor.texto())
                .contains("no autoriza correos")
                .doesNotContain("Correos registrados:");
    }

    @Test
    void lasPreguntasDeUsoNoGeneranInformeDeNegocio() {
        assertThat(service.informe("ADMINISTRADOR", "¿Cómo registro una venta?").aplica()).isFalse();
        assertThat(service.informe("ADMINISTRADOR", "¿Dónde veo los correos?").aplica()).isFalse();
        assertThat(service.informe("ADMINISTRADOR", "¿Cómo funciona el sistema de permisos?").aplica())
                .isFalse();
    }

    @Test
    void elInformeIntegralRespetaElAlcanceDelPerfil() {
        var informe = service.informe("ESPECIAL", "informe completo del negocio");

        assertThat(informe.aplica()).isTrue();
        assertThat(informe.texto())
                .contains("Informe de negocio (inventario, correos)")
                .contains("no autoriza ventas, clientes")
                .doesNotContain("Ventas registradas:")
                .doesNotContain("Clientes registrados:");
    }

    @Test
    void elPeriodoHoyFiltraLasVentas() {
        when(ventas.findAll()).thenReturn(List.of(
                venta(null, "Efectivo", EstadoVenta.CONFIRMADA,
                        "84.03", "15.97", "100", LocalDateTime.now(), null, 1, "100"),
                venta(null, "Efectivo", EstadoVenta.CONFIRMADA,
                        "168.07", "31.93", "200", LocalDateTime.now().minusDays(1), null, 1, "200")
        ));

        var informe = service.informe("ADMINISTRADOR", "¿cómo van las ventas de hoy?");

        assertThat(informe.aplica()).isTrue();
        assertThat(informe.texto())
                .contains("Período: hoy")
                .contains("Ventas registradas: 1")
                .contains("total: 100,00")
                .doesNotContain("200,00");
    }

    @Test
    void lasFormasNaturalesDePreguntarPorVentasGeneranInforme() {
        when(ventas.findAll()).thenReturn(List.of(
                venta(null, "Efectivo", EstadoVenta.CONFIRMADA,
                        "84.03", "15.97", "100", LocalDateTime.now(), null, 1, "100")
        ));

        var vendimos = service.informe("ADMINISTRADOR", "¿cuánto vendimos este mes?");
        var vendido = service.informe("ADMINISTRADOR", "¿cuánto hemos vendido hoy?");

        assertThat(vendimos.aplica()).isTrue();
        assertThat(vendimos.texto())
                .contains("Informe de ventas")
                .contains("Período: este mes")
                .contains("Ventas registradas: 1");
        assertThat(vendido.aplica()).isTrue();
        assertThat(vendido.texto())
                .contains("Informe de ventas")
                .contains("Período: hoy");
    }

    @Test
    void comoVenderNoGeneraInformeDeNegocio() {
        var informe = service.informe("ADMINISTRADOR", "¿cómo vendo un producto?");

        assertThat(informe.aplica()).isFalse();
    }

    private Producto producto(
            String codigo,
            String descripcion,
            int stock,
            String precioCompra,
            String precioVenta,
            int vendidas
    ) {
        Producto producto = new Producto();
        producto.setCodigo(codigo);
        producto.setDescripcion(descripcion);
        producto.setStock(stock);
        producto.setPrecioCompra(new BigDecimal(precioCompra));
        producto.setPrecioVenta(new BigDecimal(precioVenta));
        producto.setVentas(vendidas);
        return producto;
    }

    private Cliente cliente(Long id, String nombre, int compras) {
        Cliente cliente = new Cliente();
        cliente.setId(id);
        cliente.setNombre(nombre);
        cliente.setCompras(compras);
        cliente.setFechaCreacion(LocalDateTime.now().minusDays(1));
        cliente.setUltimaCompra(LocalDateTime.now());
        return cliente;
    }

    private Venta venta(
            Cliente cliente,
            String metodoPago,
            EstadoVenta estado,
            String neto,
            String impuesto,
            String total,
            LocalDateTime fecha,
            Producto producto,
            int cantidad,
            String precioUnitario
    ) {
        Venta venta = new Venta();
        venta.setCliente(cliente);
        venta.setMetodoPago(metodoPago);
        venta.setEstado(estado);
        venta.setNeto(new BigDecimal(neto));
        venta.setImpuesto(new BigDecimal(impuesto));
        venta.setTotal(new BigDecimal(total));
        venta.setPorcentajeImpuesto(new BigDecimal("19"));
        venta.setFecha(fecha);
        if (producto != null) {
            venta.agregarDetalle(new DetalleVenta(producto, cantidad, new BigDecimal(precioUnitario)));
        }
        return venta;
    }
}
