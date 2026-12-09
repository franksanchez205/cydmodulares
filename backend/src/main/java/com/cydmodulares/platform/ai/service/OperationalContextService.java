package com.cydmodulares.platform.ai.service;

import com.cydmodulares.platform.email.model.EmailLog;
import com.cydmodulares.platform.email.model.EstadoEmail;
import com.cydmodulares.platform.email.repository.EmailLogRepository;
import com.cydmodulares.platform.pos.cliente.model.Cliente;
import com.cydmodulares.platform.pos.cliente.repository.ClienteRepository;
import com.cydmodulares.platform.pos.producto.model.Producto;
import com.cydmodulares.platform.pos.producto.repository.ProductoRepository;
import com.cydmodulares.platform.pos.venta.model.DetalleVenta;
import com.cydmodulares.platform.pos.venta.model.EstadoVenta;
import com.cydmodulares.platform.pos.venta.model.Venta;
import com.cydmodulares.platform.pos.venta.repository.VentaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class OperationalContextService {

    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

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

    public record InformeNegocio(boolean aplica, String texto) {
    }

    private enum Area {
        VENTAS("ventas"),
        INVENTARIO("inventario"),
        CLIENTES("clientes"),
        CORREOS("correos");

        private final String etiqueta;

        Area(String etiqueta) {
            this.etiqueta = etiqueta;
        }

        String etiqueta() {
            return etiqueta;
        }
    }

    private enum Periodo {
        HOY("hoy"),
        ULTIMOS_7_DIAS("últimos 7 días"),
        MES_ACTUAL("este mes"),
        ANIO_ACTUAL("este año"),
        HISTORICO("histórico");

        private final String etiqueta;

        Periodo(String etiqueta) {
            this.etiqueta = etiqueta;
        }

        String etiqueta() {
            return etiqueta;
        }
    }

    private record Rango(LocalDateTime desde, LocalDateTime hasta) {
    }

    private static final class AcumuladoProducto {
        private final String codigo;
        private final String descripcion;
        private BigDecimal ingreso = BigDecimal.ZERO;
        private int unidades;

        private AcumuladoProducto(String codigo, String descripcion) {
            this.codigo = codigo;
            this.descripcion = descripcion;
        }
    }

    private static final class AcumuladoCliente {
        private final String nombre;
        private BigDecimal ingreso = BigDecimal.ZERO;
        private int tickets;
        private int unidades;
        private LocalDateTime ultimaCompra;

        private AcumuladoCliente(String nombre) {
            this.nombre = nombre;
        }
    }

    @Transactional(readOnly = true)
    public InformeNegocio informe(String perfil, String pregunta) {
        String normalizada = normalizar(pregunta);
        EnumSet<Area> areas = detectarAreas(normalizada);
        if (areas.isEmpty() || consultaDeUso(normalizada)) {
            return new InformeNegocio(false, "");
        }

        Periodo periodo = detectarPeriodo(normalizada);
        Rango rango = rango(periodo);

        EnumSet<Area> permitidas = EnumSet.noneOf(Area.class);
        EnumSet<Area> omitidas = EnumSet.noneOf(Area.class);
        for (Area area : Area.values()) {
            if (!areas.contains(area)) {
                continue;
            }
            if (permitida(area, perfil)) {
                permitidas.add(area);
            } else {
                omitidas.add(area);
            }
        }

        if (permitidas.isEmpty()) {
            return new InformeNegocio(true, alcance(perfil, omitidas));
        }

        boolean necesitaVentas = permitidas.contains(Area.VENTAS) || permitidas.contains(Area.CLIENTES);
        List<Producto> productos = permitidas.contains(Area.INVENTARIO) ? productoRepository.findAll() : List.of();
        List<Venta> ventas = necesitaVentas ? ventaRepository.findAll() : List.of();
        List<Cliente> clientes = permitidas.contains(Area.CLIENTES) ? clienteRepository.findAll() : List.of();
        List<EmailLog> correos = permitidas.contains(Area.CORREOS) ? emailLogRepository.findAll() : List.of();

        StringBuilder texto = new StringBuilder();
        texto.append(titulo(permitidas)).append(" · datos en vivo al ")
                .append(FORMATO_FECHA.format(LocalDate.now())).append(".\n");
        texto.append("Período: ").append(periodo.etiqueta()).append(".\n");

        for (Area area : Area.values()) {
            if (!permitidas.contains(area)) {
                continue;
            }
            texto.append('\n').append(switch (area) {
                case VENTAS -> seccionVentas(ventas, rango);
                case INVENTARIO -> seccionInventario(productos);
                case CLIENTES -> seccionClientes(clientes, ventas, rango);
                case CORREOS -> seccionCorreos(correos, rango);
            }).append('\n');
        }

        if (!omitidas.isEmpty()) {
            texto.append('\n').append(alcance(perfil, omitidas)).append('\n');
        }

        return new InformeNegocio(true, texto.toString().trim());
    }

    private String seccionVentas(List<Venta> ventas, Rango rango) {
        List<Venta> enPeriodo = ventas.stream()
                .filter(venta -> dentro(venta.getFecha(), rango))
                .toList();
        List<Venta> confirmadas = enPeriodo.stream()
                .filter(venta -> venta.getEstado() == EstadoVenta.CONFIRMADA)
                .toList();
        List<Venta> anuladas = enPeriodo.stream()
                .filter(venta -> venta.getEstado() == EstadoVenta.ANULADA)
                .toList();

        BigDecimal neto = suma(confirmadas, Venta::getNeto);
        BigDecimal impuesto = suma(confirmadas, Venta::getImpuesto);
        BigDecimal total = suma(confirmadas, Venta::getTotal);
        int unidades = confirmadas.stream().mapToInt(Venta::unidadesTotales).sum();
        int tickets = confirmadas.size();
        BigDecimal ticketPromedio = tickets == 0
                ? BigDecimal.ZERO
                : total.divide(BigDecimal.valueOf(tickets), 2, RoundingMode.HALF_UP);
        List<AcumuladoProducto> productos = resumenProductos(confirmadas);
        AcumuladoProducto lider = productos.isEmpty() ? null : productos.get(0);
        BigDecimal concentracion = lider == null ? BigDecimal.ZERO : porcentajeValor(lider.ingreso, neto);

        StringBuilder texto = new StringBuilder("Ventas\n");
        texto.append("- Ventas registradas: ").append(enPeriodo.size())
                .append(" (").append(tickets).append(" confirmadas, ")
                .append(anuladas.size()).append(" anuladas");
        if (!enPeriodo.isEmpty()) {
            texto.append("; ").append(porcentaje(anuladas.size(), enPeriodo.size()))
                    .append(" de anulación");
        }
        texto.append(").\n");
        texto.append("- Unidades vendidas: ").append(unidades)
                .append(" · ticket promedio: ").append(dinero(ticketPromedio)).append(".\n");
        texto.append("- Neto: ").append(dinero(neto))
                .append(" · IVA: ").append(dinero(impuesto))
                .append(" · total: ").append(dinero(total)).append(".\n");

        if (tickets == 0) {
            texto.append("- No hay ventas confirmadas en el período.\n");
        } else {
            texto.append("- Métodos de pago: ").append(metodosPago(confirmadas)).append(".\n");
            if (lider != null) {
                texto.append("- Producto líder por ingreso neto: ").append(lider.codigo)
                        .append(" · ").append(recortar(lider.descripcion, 50))
                        .append(" (").append(dinero(lider.ingreso)).append("; ")
                        .append(porcentaje(concentracion)).append(" del neto).\n");
            }
            texto.append("- Día con mayor total: ").append(diaMayor(confirmadas)).append(".\n");
        }
        texto.append("- Regla aplicada: solo las ventas CONFIRMADA suman; neto, IVA y total son ")
                .append("los valores persistidos por venta y total = neto + IVA. Una venta anulada ")
                .append("se excluye y la aplicación revierte su stock y sus unidades.\n");

        texto.append("Hallazgos:\n");
        if (tickets == 0) {
            texto.append("- Sin actividad confirmada en el período consultado.\n");
        } else {
            if (lider != null) {
                texto.append("- El producto ").append(lider.codigo).append(" concentra ")
                        .append(porcentaje(concentracion)).append(" del ingreso neto, con ")
                        .append(lider.unidades).append(" unidades.\n");
            }
            texto.append("- El ticket promedio es ").append(dinero(ticketPromedio))
                    .append(" y las ventas confirmadas suman ").append(dinero(total)).append(".\n");
        }

        texto.append("Riesgos:\n");
        if (!anuladas.isEmpty()) {
            texto.append("- Hay ").append(anuladas.size())
                    .append(" venta(s) anulada(s) en el período; conviene revisar el motivo y ")
                    .append("validar que el stock y las unidades del cliente se hayan revertido.\n");
        } else {
            texto.append("- Sin anulaciones registradas en el período.\n");
        }
        if (lider != null && concentracion.compareTo(BigDecimal.valueOf(60)) > 0) {
            texto.append("- Alta concentración en un solo producto: la venta depende de ")
                    .append(lider.codigo).append(".\n");
        }

        texto.append("Acciones sugeridas:\n");
        if (tickets == 0) {
            texto.append("- Registrar y confirmar ventas para habilitar el análisis del período.\n");
        } else {
            if (!anuladas.isEmpty()) {
                texto.append("- Documentar las causas de anulación y corregirlas en el POS.\n");
            }
            if (lider != null && concentracion.compareTo(BigDecimal.valueOf(60)) > 0) {
                texto.append("- Impulsar venta cruzada para reducir la dependencia de ")
                        .append(lider.codigo).append(".\n");
            } else {
                texto.append("- Usar el ticket promedio de ").append(dinero(ticketPromedio))
                        .append(" como referencia para metas de venta cruzada.\n");
            }
        }
        return texto.toString().trim();
    }

    private String seccionInventario(List<Producto> productos) {
        int skus = productos.size();
        int unidades = productos.stream().mapToInt(producto -> nz(producto.getStock())).sum();
        BigDecimal costo = productos.stream()
                .map(producto -> nz(producto.getPrecioCompra())
                        .multiply(BigDecimal.valueOf(nz(producto.getStock()))))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal venta = productos.stream()
                .map(producto -> nz(producto.getPrecioVenta())
                        .multiply(BigDecimal.valueOf(nz(producto.getStock()))))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal margen = venta.subtract(costo);
        List<Producto> porValor = productos.stream()
                .sorted(Comparator.comparing((Producto producto) -> valorStock(producto)).reversed())
                .toList();
        List<Producto> bajos = productos.stream()
                .filter(producto -> nz(producto.getStock()) <= 3)
                .sorted(Comparator.comparingInt(producto -> nz(producto.getStock())))
                .toList();
        long agotados = productos.stream().filter(producto -> nz(producto.getStock()) <= 0).count();
        long sinRotacion = productos.stream().filter(producto -> nz(producto.getVentas()) == 0).count();
        Producto mayorValor = porValor.isEmpty() ? null : porValor.get(0);
        Producto masVendido = productos.stream()
                .max(Comparator.comparingInt(producto -> nz(producto.getVentas())))
                .orElse(null);

        StringBuilder texto = new StringBuilder("Inventario\n");
        texto.append("- SKUs: ").append(skus)
                .append(" · unidades en stock: ").append(unidades)
                .append(" · agotados: ").append(agotados).append(".\n");
        texto.append("- Valor a costo: ").append(dinero(costo))
                .append(" · Valor a venta: ").append(dinero(venta))
                .append(" · margen potencial: ").append(dinero(margen))
                .append(" (").append(porcentaje(porcentajeValor(margen, costo))).append(" sobre costo; ")
                .append(porcentaje(porcentajeValor(margen, venta))).append(" sobre venta).\n");
        if (bajos.isEmpty()) {
            texto.append("- Stock bajo (≤3): ninguno.\n");
        } else {
            texto.append("- Stock bajo (≤3): ").append(bajos.stream()
                            .map(producto -> producto.getCodigo() + " (" + nz(producto.getStock()) + ")")
                            .collect(Collectors.joining(", ")))
                    .append(".\n");
        }
        if (mayorValor != null) {
            BigDecimal valorMayor = valorStock(mayorValor);
            texto.append("- Mayor valor en inventario: ").append(mayorValor.getCodigo())
                    .append(" · ").append(recortar(mayorValor.getDescripcion(), 50))
                    .append(" (").append(dinero(valorMayor)).append("; ")
                    .append(porcentaje(porcentajeValor(valorMayor, costo)))
                    .append(" del valor a costo).\n");
        }
        if (masVendido != null && nz(masVendido.getVentas()) > 0) {
            texto.append("- Más vendido (unidades acumuladas): ").append(masVendido.getCodigo())
                    .append(" · ").append(recortar(masVendido.getDescripcion(), 50))
                    .append(" (").append(nz(masVendido.getVentas())).append(" unidades).\n");
        }
        if (!productos.isEmpty()) {
            texto.append("- Detalle por SKU (stock, precio de venta, margen de la app, unidades vendidas):\n");
            productos.stream()
                    .sorted(Comparator.comparing(producto ->
                            producto.getCodigo() == null ? "" : producto.getCodigo()))
                    .limit(8)
                    .forEach(producto -> texto.append("  · ").append(producto.getCodigo())
                            .append(" · ").append(recortar(producto.getDescripcion(), 45))
                            .append(" — stock ").append(nz(producto.getStock()))
                            .append(", venta ").append(dinero(producto.getPrecioVenta()))
                            .append(", margen ").append(porcentaje(margenProducto(producto)))
                            .append(", vendidas ").append(nz(producto.getVentas())).append(".\n"));
        }
        texto.append("- Regla aplicada: el margen por producto es (precio de venta − precio de ")
                .append("compra) / precio de compra × 100; stock bajo = 3 unidades o menos.\n");

        texto.append("Hallazgos:\n");
        if (skus == 0) {
            texto.append("- Sin productos registrados.\n");
        } else {
            texto.append("- ").append(unidades).append(" unidades disponibles para ")
                    .append(skus).append(" SKUs.\n");
            texto.append("- ").append(sinRotacion)
                    .append(" SKU(s) sin unidades vendidas acumuladas.\n");
        }

        texto.append("Riesgos:\n");
        if (agotados > 0) {
            texto.append("- ").append(agotados).append(" SKU(s) agotado(s): venta detenida.\n");
        }
        if (!bajos.isEmpty()) {
            texto.append("- ").append(bajos.size())
                    .append(" SKU(s) en stock bajo: riesgo de quiebre de inventario.\n");
        }
        if (bajos.isEmpty() && agotados == 0) {
            texto.append("- Sin alertas de stock.\n");
        }
        if (mayorValor != null && costo.signum() > 0) {
            BigDecimal concentracion = porcentajeValor(valorStock(mayorValor), costo);
            if (concentracion.compareTo(BigDecimal.valueOf(70)) > 0) {
                texto.append("- Capital concentrado en ").append(mayorValor.getCodigo())
                        .append(" (").append(porcentaje(concentracion))
                        .append(" del valor a costo).\n");
            }
        }

        texto.append("Acciones sugeridas:\n");
        if (skus == 0) {
            texto.append("- Registrar productos y stock para habilitar el análisis.\n");
        } else {
            if (!bajos.isEmpty()) {
                texto.append("- Reponer con prioridad: ").append(bajos.stream()
                                .map(Producto::getCodigo)
                                .collect(Collectors.joining(", ")))
                        .append(".\n");
            }
            if (sinRotacion > 0) {
                texto.append("- Evaluar promoción o descontinuación de los SKUs sin rotación.\n");
            }
            if (bajos.isEmpty() && sinRotacion == 0) {
                texto.append("- Mantener el nivel de stock y revisar la rotación semanal.\n");
            }
        }
        return texto.toString().trim();
    }

    private String seccionClientes(List<Cliente> clientes, List<Venta> ventas, Rango rango) {
        List<Venta> confirmadas = ventas.stream()
                .filter(venta -> venta.getEstado() == EstadoVenta.CONFIRMADA)
                .filter(venta -> dentro(venta.getFecha(), rango))
                .toList();

        Map<Long, AcumuladoCliente> porCliente = new LinkedHashMap<>();
        for (Venta venta : confirmadas) {
            Cliente cliente = venta.getCliente();
            if (cliente == null || cliente.getId() == null) {
                continue;
            }
            AcumuladoCliente acumulado = porCliente.computeIfAbsent(cliente.getId(),
                    id -> new AcumuladoCliente(cliente.getNombre() == null
                            ? "Cliente sin nombre"
                            : cliente.getNombre()));
            acumulado.tickets++;
            acumulado.unidades += venta.unidadesTotales();
            acumulado.ingreso = acumulado.ingreso.add(nz(venta.getTotal()));
            if (venta.getFecha() != null
                    && (acumulado.ultimaCompra == null
                    || venta.getFecha().isAfter(acumulado.ultimaCompra))) {
                acumulado.ultimaCompra = venta.getFecha();
            }
        }

        BigDecimal ingreso = suma(confirmadas, Venta::getTotal);
        int tickets = confirmadas.size();
        BigDecimal ticketPromedio = tickets == 0
                ? BigDecimal.ZERO
                : ingreso.divide(BigDecimal.valueOf(tickets), 2, RoundingMode.HALF_UP);
        int totalClientes = clientes.size();
        long nuevos = clientes.stream()
                .filter(cliente -> dentro(cliente.getFechaCreacion(), rango))
                .count();
        int unidadesFicha = clientes.stream().mapToInt(cliente -> nz(cliente.getCompras())).sum();
        int conCompra = porCliente.size();
        long recurrentes = porCliente.values().stream().filter(cliente -> cliente.tickets > 1).count();
        int sinCompra = Math.max(0, totalClientes - conCompra);
        List<AcumuladoCliente> ranking = porCliente.values().stream()
                .sorted(Comparator.comparing((AcumuladoCliente cliente) -> cliente.ingreso).reversed())
                .toList();
        BigDecimal concentracion = ranking.isEmpty()
                ? BigDecimal.ZERO
                : porcentajeValor(ranking.get(0).ingreso, ingreso);

        StringBuilder texto = new StringBuilder("Clientes\n");
        texto.append("- Clientes registrados: ").append(totalClientes)
                .append(" · nuevos en el período: ").append(nuevos)
                .append(" · con compra confirmada en el período: ").append(conCompra);
        if (totalClientes > 0) {
            texto.append(" (").append(porcentaje(conCompra, totalClientes)).append(")");
        }
        texto.append(".\n");
        texto.append("- Unidades en fichas: ").append(unidadesFicha)
                .append(" (la ficha cuenta unidades, no tickets) · tickets confirmados: ")
                .append(tickets).append(" · ticket promedio: ").append(dinero(ticketPromedio))
                .append(".\n");
        texto.append("- Ingreso confirmado: ").append(dinero(ingreso))
                .append(" · recurrentes (>1 ticket): ").append(recurrentes)
                .append(" de ").append(conCompra);
        if (conCompra > 0) {
            texto.append(" (").append(porcentaje(recurrentes, conCompra)).append(")");
        }
        texto.append(".\n");
        if (ranking.isEmpty()) {
            texto.append("- No hay clientes con compras confirmadas en el período.\n");
        } else {
            AcumuladoCliente mayor = ranking.get(0);
            texto.append("- Mayor cliente: ").append(mayor.nombre).append(" (")
                    .append(dinero(mayor.ingreso)).append("; ")
                    .append(porcentaje(concentracion)).append(" del ingreso).\n");
            texto.append("- Detalle por cliente:\n");
            ranking.stream().limit(8).forEach(cliente -> texto.append("  · ")
                    .append(cliente.nombre)
                    .append(" — unidades vendidas en el período: ").append(nz(cliente.unidades))
                    .append("; tickets: ").append(cliente.tickets)
                    .append("; ingreso: ").append(dinero(cliente.ingreso))
                    .append(" (").append(porcentaje(porcentajeValor(cliente.ingreso, ingreso)))
                    .append("); última compra: ")
                    .append(cliente.ultimaCompra == null
                            ? "sin fecha"
                            : FORMATO_FECHA.format(cliente.ultimaCompra.toLocalDate()))
                    .append(".\n"));
        }
        texto.append("- Regla aplicada: el campo compras de la ficha suma unidades, no tickets; ")
                .append("la anulación revierte unidades y stock, pero no la fecha de última compra.\n");

        texto.append("Hallazgos:\n");
        if (totalClientes == 0) {
            texto.append("- Sin clientes registrados.\n");
        } else {
            texto.append("- ").append(conCompra).append(" de ").append(totalClientes)
                    .append(" clientes compraron en el período; ").append(sinCompra)
                    .append(" no registran compras en el período.\n");
            if (conCompra > 0) {
                texto.append("- La recompra alcanza al ").append(porcentaje(recurrentes, conCompra))
                        .append(" de los clientes con compra.\n");
            }
        }

        texto.append("Riesgos:\n");
        if (concentracion.compareTo(BigDecimal.valueOf(70)) > 0) {
            texto.append("- Alta dependencia del mayor cliente: ")
                    .append(porcentaje(concentracion)).append(" del ingreso.\n");
        }
        if (totalClientes > 0 && conCompra == 0) {
            texto.append("- Ningún cliente registró compras confirmadas en el período.\n");
        }
        if (totalClientes == 0) {
            texto.append("- Sin base de clientes para analizar.\n");
        }
        if (concentracion.compareTo(BigDecimal.valueOf(70)) <= 0 && totalClientes > 0 && conCompra > 0) {
            texto.append("- Cartera sin concentración extrema en el período.\n");
        }

        texto.append("Acciones sugeridas:\n");
        if (totalClientes == 0) {
            texto.append("- Registrar clientes para habilitar el análisis de cartera.\n");
        } else {
            if (sinCompra > 0) {
                texto.append("- Reactivar a los ").append(sinCompra)
                        .append(" clientes sin compras en el período.\n");
            }
            if (recurrentes == 0 && conCompra > 0) {
                texto.append("- Implementar una acción de fidelización para lograr recompras.\n");
            }
            if (recurrentes > 0) {
                texto.append("- Mantener seguimiento a los clientes recurrentes y su ticket promedio.\n");
            }
        }
        return texto.toString().trim();
    }

    private String seccionCorreos(List<EmailLog> correos, Rango rango) {
        List<EmailLog> enPeriodo = correos.stream()
                .filter(correo -> dentro(correo.getFechaCreacion(), rango))
                .toList();
        long total = enPeriodo.size();
        long enviados = enPeriodo.stream()
                .filter(correo -> correo.getEstado() == EstadoEmail.ENVIADO)
                .count();
        long fallidos = enPeriodo.stream()
                .filter(correo -> correo.getEstado() == EstadoEmail.FALLIDO)
                .count();
        BigDecimal tasaEntrega = total == 0
                ? BigDecimal.ZERO
                : BigDecimal.valueOf(enviados).multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
        List<Map.Entry<String, Long>> errores = enPeriodo.stream()
                .filter(correo -> correo.getEstado() == EstadoEmail.FALLIDO)
                .collect(Collectors.groupingBy(
                        correo -> textoError(correo.getError()), Collectors.counting()))
                .entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .toList();
        List<Map.Entry<String, Long>> asuntos = enPeriodo.stream()
                .collect(Collectors.groupingBy(
                        correo -> correo.getAsunto() == null || correo.getAsunto().isBlank()
                                ? "sin asunto"
                                : correo.getAsunto(),
                        Collectors.counting()))
                .entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .toList();

        StringBuilder texto = new StringBuilder("Correos\n");
        texto.append("- Correos registrados: ").append(total)
                .append(" · enviados: ").append(enviados)
                .append(" · fallidos: ").append(fallidos);
        if (total > 0) {
            texto.append(" (").append(porcentaje(fallidos, total)).append(" de fallo)");
        }
        texto.append(".\n");
        texto.append("- Tasa de entrega: ").append(porcentaje(tasaEntrega)).append(".\n");
        if (!errores.isEmpty()) {
            Map.Entry<String, Long> principal = errores.get(0);
            texto.append("- Principal causa de fallo: ").append(principal.getKey())
                    .append(" (").append(principal.getValue()).append(").\n");
        }
        if (!asuntos.isEmpty()) {
            Map.Entry<String, Long> asunto = asuntos.get(0);
            texto.append("- Asunto más frecuente: ").append(recortar(asunto.getKey(), 90))
                    .append(" (").append(asunto.getValue()).append(").\n");
        }
        texto.append("- Regla aplicada: el estado proviene del registro de correos; el agente ")
                .append("no envía correos ni modifica envíos.\n");

        texto.append("Hallazgos:\n");
        if (total == 0) {
            texto.append("- Sin correos registrados en el período.\n");
        } else {
            texto.append("- ").append(enviados).append(" de ").append(total)
                    .append(" correos entregados (").append(porcentaje(tasaEntrega)).append(").\n");
        }

        texto.append("Riesgos:\n");
        if (fallidos > 0) {
            texto.append("- ").append(fallidos).append(" correo(s) fallido(s); ")
                    .append("los enlaces de recuperación pueden no llegar al usuario.\n");
        } else if (total > 0) {
            texto.append("- Sin fallos registrados en el período.\n");
        } else {
            texto.append("- Sin actividad de correos para evaluar la entrega.\n");
        }

        texto.append("Acciones sugeridas:\n");
        if (total == 0) {
            texto.append("- Enviar un correo de prueba para validar la configuración.\n");
        } else if (fallidos > 0) {
            texto.append("- Revisar la configuración de SendGrid y reintentar los envíos fallidos.\n");
        } else {
            texto.append("- Mantener el seguimiento de entregas y rebotes.\n");
        }
        return texto.toString().trim();
    }

    private List<AcumuladoProducto> resumenProductos(List<Venta> ventas) {
        Map<String, AcumuladoProducto> porCodigo = new LinkedHashMap<>();
        for (Venta venta : ventas) {
            for (DetalleVenta detalle : venta.getDetalles()) {
                Producto producto = detalle.getProducto();
                if (producto == null) {
                    continue;
                }
                String codigo = producto.getCodigo() == null ? "sin código" : producto.getCodigo();
                AcumuladoProducto acumulado = porCodigo.computeIfAbsent(codigo,
                        clave -> new AcumuladoProducto(clave, producto.getDescripcion()));
                acumulado.ingreso = acumulado.ingreso.add(nz(detalle.getSubtotal()));
                acumulado.unidades += nz(detalle.getCantidad());
            }
        }
        return porCodigo.values().stream()
                .sorted(Comparator.comparing((AcumuladoProducto producto) -> producto.ingreso).reversed())
                .toList();
    }

    private String metodosPago(List<Venta> ventas) {
        Map<String, Integer> conteo = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        Map<String, BigDecimal> totales = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (Venta venta : ventas) {
            String metodo = normalizarMetodo(venta.getMetodoPago());
            conteo.merge(metodo, 1, Integer::sum);
            totales.merge(metodo, nz(venta.getTotal()), BigDecimal::add);
        }
        return conteo.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .map(entrada -> entrada.getKey() + " (" + entrada.getValue() + " ventas, "
                        + dinero(totales.get(entrada.getKey())) + ")")
                .collect(Collectors.joining("; "));
    }

    private String normalizarMetodo(String metodo) {
        if (metodo == null || metodo.isBlank()) {
            return "sin definir";
        }
        return metodo.trim().replaceAll("\\s+", " ");
    }

    private String diaMayor(List<Venta> ventas) {
        Map<LocalDate, BigDecimal> porDia = new TreeMap<>();
        for (Venta venta : ventas) {
            if (venta.getFecha() == null) {
                continue;
            }
            porDia.merge(venta.getFecha().toLocalDate(), nz(venta.getTotal()), BigDecimal::add);
        }
        return porDia.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(entrada -> FORMATO_FECHA.format(entrada.getKey())
                        + " (" + dinero(entrada.getValue()) + ")")
                .orElse("sin fechas registradas");
    }

    private BigDecimal suma(List<Venta> ventas, Function<Venta, BigDecimal> campo) {
        return ventas.stream()
                .map(campo)
                .map(this::nz)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal valorStock(Producto producto) {
        return nz(producto.getPrecioCompra())
                .multiply(BigDecimal.valueOf(nz(producto.getStock())));
    }

    private BigDecimal margenProducto(Producto producto) {
        BigDecimal compra = nz(producto.getPrecioCompra());
        if (compra.signum() <= 0) {
            return BigDecimal.ZERO;
        }
        return nz(producto.getPrecioVenta()).subtract(compra)
                .multiply(BigDecimal.valueOf(100))
                .divide(compra, 2, RoundingMode.HALF_UP);
    }

    private BigDecimal porcentajeValor(BigDecimal parte, BigDecimal total) {
        BigDecimal base = nz(total);
        if (base.signum() <= 0) {
            return BigDecimal.ZERO;
        }
        return nz(parte).multiply(BigDecimal.valueOf(100))
                .divide(base, 2, RoundingMode.HALF_UP);
    }

    private String porcentaje(long parte, long total) {
        if (total <= 0) {
            return "0,00 %";
        }
        return porcentaje(BigDecimal.valueOf(parte).multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP));
    }

    private String porcentaje(BigDecimal valor) {
        return formato(valor, 2) + " %";
    }

    private String dinero(BigDecimal valor) {
        return formato(valor, 2);
    }

    private String formato(BigDecimal valor, int decimales) {
        DecimalFormatSymbols simbolos = new DecimalFormatSymbols(Locale.ROOT);
        simbolos.setGroupingSeparator('.');
        simbolos.setDecimalSeparator(',');
        DecimalFormat formato = new DecimalFormat(decimales == 0 ? "#,##0" : "#,##0.00", simbolos);
        formato.setRoundingMode(RoundingMode.HALF_UP);
        return formato.format(nz(valor).setScale(decimales, RoundingMode.HALF_UP));
    }

    private BigDecimal nz(BigDecimal valor) {
        return valor == null ? BigDecimal.ZERO : valor;
    }

    private int nz(Integer valor) {
        return valor == null ? 0 : valor;
    }

    private String textoError(String error) {
        if (error == null || error.isBlank()) {
            return "sin detalle";
        }
        return recortar(error, 90);
    }

    private String recortar(String texto, int maximo) {
        String limpio = texto == null ? "" : texto.trim().replaceAll("\\s+", " ");
        return limpio.length() <= maximo ? limpio : limpio.substring(0, maximo) + "…";
    }

    private EnumSet<Area> detectarAreas(String normalizada) {
        EnumSet<Area> areas = EnumSet.noneOf(Area.class);
        if (contiene(normalizada, "stock|inventario|producto|sku|reponer|agotad")) {
            areas.add(Area.INVENTARIO);
        }
        if (contiene(normalizada, "\\bventas?\\b|\\bvend(?:i|io|imos|ieron|id[oa]s?|iendo)\\b|"
                + "ingreso|factur|ticket|anulad|pago|efectivo|tarjeta")) {
            areas.add(Area.VENTAS);
        }
        if (contiene(normalizada, "cliente|recompra|fideliz|compra")) {
            areas.add(Area.CLIENTES);
        }
        if (contiene(normalizada, "correo|email|envio|entrega|sendgrid|notificacion")) {
            areas.add(Area.CORREOS);
        }

        boolean general = contiene(normalizada,
                "integral|panorama|negocio completo|todo el negocio|informe general|"
                        + "resumen general|estado del negocio|situacion del negocio|"
                        + "como va el negocio|como esta el negocio|como vamos");
        if (general || (areas.isEmpty() && contiene(normalizada, "informe|reporte|resumen"))) {
            areas.addAll(EnumSet.allOf(Area.class));
        }
        return areas;
    }

    private boolean consultaDeUso(String normalizada) {
        boolean pideComo = normalizada.matches(".*\\b(como|donde|pasos|procedimiento)\\b.*");
        boolean verboUso = normalizada.matches(".*\\b(registrar|registro|registra|registran|"
                + "crear|creo|crea|crean|editar|edito|edita|anular|anulo|anula|enviar|envio|"
                + "envia|configurar|configuro|configura|funciona|funcionan|usar|uso|usa|ver|veo|"
                + "consultar|consulto|revisar|reviso|buscar|busco|hacer|hago|hace|"
                + "comprar|compro|vender|vendo|vende|vendemos)\\b.*");
        return pideComo && verboUso;
    }

    private boolean contiene(String texto, String patron) {
        return texto.matches(".*(" + patron + ").*");
    }

    private Periodo detectarPeriodo(String normalizada) {
        if (contiene(normalizada, "hoy")) {
            return Periodo.HOY;
        }
        if (contiene(normalizada, "semana|ultimos 7|ultimas 24|7 dias")) {
            return Periodo.ULTIMOS_7_DIAS;
        }
        if (contiene(normalizada, "este mes|mes actual|del mes|mensual")) {
            return Periodo.MES_ACTUAL;
        }
        if (contiene(normalizada, "este ano|ano actual|anual")) {
            return Periodo.ANIO_ACTUAL;
        }
        return Periodo.HISTORICO;
    }

    private Rango rango(Periodo periodo) {
        LocalDate hoy = LocalDate.now();
        LocalDateTime desde = switch (periodo) {
            case HOY -> hoy.atStartOfDay();
            case ULTIMOS_7_DIAS -> hoy.minusDays(6).atStartOfDay();
            case MES_ACTUAL -> hoy.withDayOfMonth(1).atStartOfDay();
            case ANIO_ACTUAL -> hoy.withDayOfYear(1).atStartOfDay();
            case HISTORICO -> null;
        };
        return new Rango(desde, LocalDateTime.now());
    }

    private boolean dentro(LocalDateTime fecha, Rango rango) {
        if (fecha == null) {
            return rango.desde() == null;
        }
        boolean despuesDelInicio = rango.desde() == null || !fecha.isBefore(rango.desde());
        return despuesDelInicio && !fecha.isAfter(rango.hasta());
    }

    private boolean permitida(Area area, String perfil) {
        return switch (area) {
            case INVENTARIO -> true;
            case VENTAS -> "ADMINISTRADOR".equals(perfil) || "VENDEDOR".equals(perfil);
            case CLIENTES -> "ADMINISTRADOR".equals(perfil);
            case CORREOS -> "ADMINISTRADOR".equals(perfil) || "ESPECIAL".equals(perfil);
        };
    }

    private EnumSet<Area> areasPermitidas(String perfil) {
        EnumSet<Area> permitidas = EnumSet.noneOf(Area.class);
        for (Area area : Area.values()) {
            if (permitida(area, perfil)) {
                permitidas.add(area);
            }
        }
        return permitidas;
    }

    private String titulo(EnumSet<Area> areas) {
        if (areas.size() == 1) {
            return "Informe de " + areas.iterator().next().etiqueta();
        }
        if (areas.size() == Area.values().length) {
            return "Informe integral del negocio";
        }
        return "Informe de negocio ("
                + areas.stream().map(Area::etiqueta).collect(Collectors.joining(", "))
                + ")";
    }

    private String alcance(String perfil, EnumSet<Area> omitidas) {
        String omitidasTexto = omitidas.stream()
                .map(Area::etiqueta)
                .collect(Collectors.joining(", "));
        String permitidasTexto = areasPermitidas(perfil).stream()
                .map(Area::etiqueta)
                .collect(Collectors.joining(", "));
        String detalle = permitidasTexto.isBlank()
                ? "No hay secciones de negocio disponibles para tu perfil."
                : "Puedo darte información de " + permitidasTexto + " si lo solicitas.";
        return "Tu perfil " + perfil + " no autoriza " + omitidasTexto + ". " + detalle;
    }

    private String normalizar(String pregunta) {
        return Normalizer.normalize(pregunta == null ? "" : pregunta, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ")
                .trim();
    }
}
