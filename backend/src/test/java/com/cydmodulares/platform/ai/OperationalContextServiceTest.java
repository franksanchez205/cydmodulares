package com.cydmodulares.platform.ai;

import com.cydmodulares.platform.ai.service.OperationalContextService;
import com.cydmodulares.platform.email.repository.EmailLogRepository;
import com.cydmodulares.platform.pos.cliente.repository.ClienteRepository;
import com.cydmodulares.platform.pos.producto.repository.ProductoRepository;
import com.cydmodulares.platform.pos.venta.repository.VentaRepository;
import org.junit.jupiter.api.Test;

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
        when(correos.findAll()).thenReturn(List.of());
        when(correos.count()).thenReturn(0L);
        when(clientes.count()).thenReturn(3L);
    }

    @Test
    void elVendedorNoVeClientesNiCorreos() {
        String contexto = service.contexto("VENDEDOR", "¿cuántas ventas hay?");

        assertThat(contexto).contains("Productos registrados").contains("Ventas confirmadas");
        assertThat(contexto).doesNotContain("Clientes registrados").doesNotContain("Correos registrados");
    }

    @Test
    void elEspecialVeProductosYCorreosPeroNoClientesNiVentas() {
        String contexto = service.contexto("ESPECIAL", "resumen de productos y correos");

        assertThat(contexto).contains("Productos registrados").contains("Correos registrados");
        assertThat(contexto).doesNotContain("Clientes registrados").doesNotContain("Ventas confirmadas");
    }

    @Test
    void elAdministradorVeTodoElContextoOperativo() {
        String contexto = service.contexto("ADMINISTRADOR", "resumen de clientes, ventas y correos");

        assertThat(contexto)
                .contains("Productos registrados")
                .contains("Ventas confirmadas")
                .contains("Clientes registrados: 3")
                .contains("Correos registrados");
    }

    @Test
    void preguntasFueraDelDominioOperativoNoTraenDatos() {
        assertThat(service.contexto("ADMINISTRADOR", "¿cómo funciona el sistema de permisos?"))
                .isEmpty();
    }
}
