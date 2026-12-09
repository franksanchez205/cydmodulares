package com.cydmodulares.platform.ai.service;

import com.cydmodulares.platform.email.model.EstadoEmail;
import com.cydmodulares.platform.email.repository.EmailLogRepository;
import com.cydmodulares.platform.pos.cliente.repository.ClienteRepository;
import com.cydmodulares.platform.pos.producto.model.Producto;
import com.cydmodulares.platform.pos.producto.repository.ProductoRepository;
import com.cydmodulares.platform.pos.venta.model.EstadoVenta;
import com.cydmodulares.platform.pos.venta.model.Venta;
import com.cydmodulares.platform.pos.venta.repository.VentaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

@Service
public class OperationalContextService {

    private final ProductoRepository productoRepository;
    private final VentaRepository ventaRepository;
    private final ClienteRepository clienteRepository;
    private final EmailLogRepository emailLogRepository;

    public OperationalContextService(
            ProductoRepository productoRepository,
            VentaRepository ventaRepository,
            ClienteRepository clienteRepository,
            EmailLogRepository emailLogRepository
    ) {
        this.productoRepository = productoRepository;
        this.ventaRepository = ventaRepository;
        this.clienteRepository = clienteRepository;
        this.emailLogRepository = emailLogRepository;
    }

    @Transactional(readOnly = true)
    public String contexto(String perfil, String pregunta) {
        if (!consultaOperativa(pregunta)) {
            return "";
        }

        List<Producto> productos = productoRepository.findAll();
        int stock = productos.stream().mapToInt(Producto::getStock).sum();
        long stockBajo = productos.stream().filter(producto -> producto.getStock() <= 3).count();

        StringBuilder texto = new StringBuilder("Datos operativos en vivo, solo lectura. ");
        texto.append("Productos registrados: ").append(productos.size())
                .append(", con ").append(stock).append(" unidades en stock y ")
                .append(stockBajo).append(" con stock bajo (3 o menos).\n");

        if ("ADMINISTRADOR".equals(perfil) || "VENDEDOR".equals(perfil)) {
            List<Venta> ventas = ventaRepository.findAll();
            List<Venta> confirmadas = ventas.stream()
                    .filter(venta -> venta.getEstado() == EstadoVenta.CONFIRMADA)
                    .toList();
            int unidades = confirmadas.stream().mapToInt(Venta::unidadesTotales).sum();
            BigDecimal ingreso = confirmadas.stream()
                    .map(Venta::getTotal)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            texto.append("Ventas confirmadas: ").append(confirmadas.size())
                    .append(" de ").append(ventas.size()).append(" registradas, con ")
                    .append(unidades).append(" unidades vendidas e ingreso confirmado de ")
                    .append(ingreso.toPlainString()).append(".\n");
        }

        if ("ADMINISTRADOR".equals(perfil)) {
            texto.append("Clientes registrados: ").append(clienteRepository.count()).append(".\n");
        }

        if ("ADMINISTRADOR".equals(perfil) || "ESPECIAL".equals(perfil)) {
            long fallidos = emailLogRepository.findAll().stream()
                    .filter(log -> log.getEstado() == EstadoEmail.FALLIDO)
                    .count();
            texto.append("Correos registrados: ").append(emailLogRepository.count())
                    .append(", con ").append(fallidos).append(" fallidos.\n");
        }

        return texto.toString();
    }

    private boolean consultaOperativa(String pregunta) {
        String normalizada = Normalizer.normalize(pregunta == null ? "" : pregunta, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
        return normalizada.matches(".*\\b(venta|ventas|stock|inventario|producto|productos|cliente|clientes|correo|correos|ingreso|total|hoy)\\b.*");
    }
}
