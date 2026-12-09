package com.cydmodulares.platform.ai.crew;

import com.cydmodulares.platform.pos.producto.model.Producto;
import com.cydmodulares.platform.pos.producto.repository.ProductoRepository;
import com.cydmodulares.platform.pos.venta.model.DetalleVenta;
import com.cydmodulares.platform.pos.venta.model.EstadoVenta;
import com.cydmodulares.platform.pos.venta.model.Venta;
import com.cydmodulares.platform.pos.venta.repository.VentaRepository;
import com.cydmodulares.platform.shared.error.BadRequestException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Construye la foto operativa del período con consultas de solo lectura.
 * No expone datos personales: los vendedores se etiquetan de forma anónima
 * y los clientes solo se cuentan de forma agregada.
 */
@Service
public class ResumenOperativoService {

    private final VentaRepository ventaRepository;
    private final ProductoRepository productoRepository;
    private final BigDecimal tasaImpuestoPct;

    public ResumenOperativoService(
            VentaRepository ventaRepository,
            ProductoRepository productoRepository,
            @Value("${app.pos.impuesto-porcentaje:19}") BigDecimal tasaImpuestoPct
    ) {
        this.ventaRepository = ventaRepository;
        this.productoRepository = productoRepository;
        this.tasaImpuestoPct = tasaImpuestoPct;
    }

    @Transactional(readOnly = true)
    public ResumenEjecutivoCrew.DatosOperativos cargar(LocalDate desde, LocalDate hasta) {
        if (desde == null || hasta == null || desde.isAfter(hasta)) {
            throw new BadRequestException("El rango de fechas del resumen es inválido.");
        }

        List<Venta> ventas = ventaRepository
                .findByFechaBetweenOrderByFechaDesc(desde.atStartOfDay(), hasta.atTime(LocalTime.MAX))
                .stream()
                .filter(venta -> venta.getEstado() == EstadoVenta.CONFIRMADA)
                .toList();

        Map<String, String> etiquetasVendedor = new LinkedHashMap<>();
        Map<Long, Integer> comprasPorCliente = new LinkedHashMap<>();
        List<ResumenEjecutivoCrew.DatosOperativos.VentaDato> ventasDato = new ArrayList<>();
        int unidades = 0;

        for (Venta venta : ventas) {
            List<ResumenEjecutivoCrew.DatosOperativos.ItemDato> items = new ArrayList<>();
            for (DetalleVenta detalle : venta.getDetalles()) {
                items.add(new ResumenEjecutivoCrew.DatosOperativos.ItemDato(
                        detalle.getProducto().getCodigo(),
                        detalle.getCantidad(),
                        detalle.getPrecioUnitario()));
                unidades += detalle.getCantidad();
            }
            if (venta.getCliente() != null && venta.getCliente().getId() != null) {
                comprasPorCliente.merge(venta.getCliente().getId(), 1, Integer::sum);
            }
            ventasDato.add(new ResumenEjecutivoCrew.DatosOperativos.VentaDato(
                    venta.getCodigo(),
                    venta.getFecha().toLocalDate(),
                    etiquetaVendedor(etiquetasVendedor, venta),
                    venta.getMetodoPago(),
                    venta.getPorcentajeImpuesto(),
                    venta.getNeto(),
                    venta.getImpuesto(),
                    venta.getTotal(),
                    items));
        }

        List<ResumenEjecutivoCrew.DatosOperativos.ProductoDato> productosDato =
                productoRepository.findAll().stream()
                        .map(this::productoDato)
                        .toList();

        int recurrentes = (int) comprasPorCliente.values().stream()
                .filter(compras -> compras > 1)
                .count();

        return new ResumenEjecutivoCrew.DatosOperativos(
                desde + " a " + hasta,
                tasaImpuestoPct,
                ventasDato,
                productosDato,
                comprasPorCliente.size(),
                recurrentes,
                unidades
        );
    }

    private ResumenEjecutivoCrew.DatosOperativos.ProductoDato productoDato(Producto producto) {
        String categoria = producto.getCategoria() == null
                ? "sin categoria"
                : producto.getCategoria().getNombre();
        return new ResumenEjecutivoCrew.DatosOperativos.ProductoDato(
                producto.getCodigo(),
                categoria,
                producto.getPrecioCompra(),
                producto.getPrecioVenta(),
                producto.getStock(),
                producto.getVentas()
        );
    }

    private String etiquetaVendedor(Map<String, String> etiquetas, Venta venta) {
        if (venta.getVendedor() == null || venta.getVendedor().getUsuario() == null) {
            return "vendedor_no_disponible";
        }
        String clave = venta.getVendedor().getUsuario();
        String existente = etiquetas.get(clave);
        if (existente != null) {
            return existente;
        }
        String etiqueta = "vendedor_" + (etiquetas.size() + 1);
        etiquetas.put(clave, etiqueta);
        return etiqueta;
    }
}
