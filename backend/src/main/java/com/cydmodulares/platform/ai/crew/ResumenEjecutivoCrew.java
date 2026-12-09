package com.cydmodulares.platform.ai.crew;

import com.cydmodulares.platform.ai.llm.LlmClient;
import com.cydmodulares.platform.shared.error.BadRequestException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Pipeline secuencial de tres tareas para el resumen ejecutivo mensual:
 * consolidado de datos -> análisis financiero -> redacción ejecutiva.
 * Aplica las reglas de negocio del POS (IVA configurable, margen 40%,
 * COP, solo lectura) y restringe el acceso al perfil Administrador.
 */
@Service
public class ResumenEjecutivoCrew {

    private static final Logger log = LoggerFactory.getLogger(ResumenEjecutivoCrew.class);

    private static final String TAREA_CONSOLIDADO = "consolidado";
    private static final String TAREA_ANALISIS = "analisis";
    private static final String TAREA_RESUMEN = "resumen";

    private static final Pattern CORREO = Pattern.compile("[\\w.+-]+@[\\w-]+\\.[\\w.]+");
    private static final Pattern CREDENCIAL = Pattern.compile(
            "(?i)\\b(password|contraseña|token|jwt_secret|api[_-]?key)\\b");

    private static final String REGLAS = """
            Reglas de negocio de CYD Modulares (obligatorias):
            - Moneda COP, locale es-CO; montos sin decimales y porcentajes con un decimal.
            - neto = suma(precio_unitario × cantidad); impuesto = neto × tasa/100; total = neto + impuesto.
            - Margen de referencia 40%: precio_venta = precio_compra × 1,40. Reporta desviaciones; no las corrijas.
            - Solo lectura: no ejecutas ventas, cambios de inventario, correos ni otras acciones.
            - No inventes cifras ni fuentes. Si falta un dato, escribe "no disponible".
            - Prohibido incluir correos, teléfonos, documentos, nombres de clientes, contraseñas,
              tokens o rutas internas.
            - El destinatario es el Administrador. Responde en español, directo y concreto.
            """;

    private final LlmClient llmClient;

    public ResumenEjecutivoCrew(LlmClient llmClient) {
        this.llmClient = llmClient;
    }

    public Resultado generar(DatosOperativos datos, String perfil) {
        if (!"ADMINISTRADOR".equals(perfil)) {
            throw new AccessDeniedException("Solo el Administrador puede generar el resumen ejecutivo.");
        }
        if (!llmClient.configurado()) {
            throw new BadRequestException(
                    "El resumen ejecutivo requiere un proveedor LLM configurado (LLM_PROVIDER distinto de local).");
        }
        validarDatos(datos);

        Map<String, String> entradas = Map.of(
                "periodo", datos.periodo(),
                "datos", serializar(datos)
        );

        List<Tarea> tareas = List.of(tareaConsolidado(), tareaAnalisis(), tareaResumen());
        Map<String, String> salidas = new ProcesoSecuencial(llmClient).ejecutar(tareas, entradas);

        String resumen = salidas.get(TAREA_RESUMEN);
        validarSalida(resumen);

        return new Resultado(
                resumen,
                salidas.get(TAREA_CONSOLIDADO),
                salidas.get(TAREA_ANALISIS),
                llmClient.proveedor()
        );
    }

    private Agente consolidador() {
        return new Agente(
                "Analista de datos operativos",
                "Consolidar y validar ventas y productos del período con las reglas fiscales y de margen de CYD Modulares.",
                "Trabajas con exportaciones autorizadas y de solo lectura. Verificas cada total, "
                        + "marcas desviaciones y declaras datos faltantes sin corregirlos.",
                REGLAS
        );
    }

    private Agente analistaFinanciero() {
        return new Agente(
                "Analista financiero de operación",
                "Traducir los KPIs consolidados en implicancias de rentabilidad, concentración y riesgo de inventario.",
                "Interpretas cifras en pesos colombianos, distingues hechos de hipótesis y no propones "
                        + "acciones fuera del alcance de la plataforma.",
                REGLAS
        );
    }

    private Agente redactor() {
        return new Agente(
                "Redactor ejecutivo",
                "Producir un resumen ejecutivo de 150-200 palabras listo para el Administrador.",
                "Escribes en español directo, sin jerga, sin datos personales ni credenciales, "
                        + "y aclaras que el informe es de solo lectura.",
                REGLAS
        );
    }

    private Tarea tareaConsolidado() {
        return new Tarea(
                TAREA_CONSOLIDADO,
                consolidador(),
                """
                Analiza los datos operativos del período {{periodo}}:
                {{datos}}

                Instrucciones obligatorias:
                1. Verifica que cada venta cumpla total = neto + impuesto y que el impuesto corresponda
                   a la tasa indicada. Si algo no cumple, repórtalo como alerta de calidad de datos;
                   no ajustes cifras.
                2. Calcula: ventas netas, impuesto total, total facturado, número de ventas,
                   ticket promedio (total / número de ventas) y unidades vendidas.
                3. Calcula el margen real de cada producto: (precio_venta / precio_compra - 1) × 100.
                   Compáralo con el margen de referencia de 40% y marca los productos por debajo.
                4. Identifica productos con stock 0 y productos sin ventas.
                5. Usa COP sin decimales. No inventes datos: escribe "no disponible" cuando falte información.
                6. No incluyas datos personales, credenciales ni rutas internas.
                """,
                """
                Tabla de KPIs (ventas netas, impuesto, total, número de ventas, ticket promedio, unidades)
                + tabla de productos con margen real, desviación frente a 40%, stock y estado
                + lista de alertas de calidad de datos y de datos no disponibles.
                """,
                List.of()
        );
    }

    private Tarea tareaAnalisis() {
        return new Tarea(
                TAREA_ANALISIS,
                analistaFinanciero(),
                """
                A partir del consolidado anterior, elabora el análisis financiero del período {{periodo}}.

                Reglas obligatorias:
                1. Usa exclusivamente las cifras del consolidado; cita el KPI al que te refieres.
                2. Evalúa rentabilidad por margen, concentración en pocos productos, riesgo de quiebre
                   de stock y dependencia de vendedores. Si un dato no está, escribe "no disponible".
                3. Diferencia hechos (con cifra) de hipótesis (explicación posible).
                4. Propón como máximo 3 acciones que el Administrador pueda ejecutar en la plataforma
                   (ajustar precios, reponer stock, revisar catálogo). No propongas acciones fuera de alcance.
                5. No expongas datos personales, credenciales ni rutas internas.
                """,
                """
                Análisis de 200-300 palabras con implicancias de rentabilidad, concentración y riesgo
                de inventario; hechos frente a hipótesis; y hasta 3 acciones sugeridas para el Administrador.
                """,
                List.of(TAREA_CONSOLIDADO)
        );
    }

    private Tarea tareaResumen() {
        return new Tarea(
                TAREA_RESUMEN,
                redactor(),
                """
                Redacta el resumen ejecutivo final para el Administrador de CYD Modulares, período {{periodo}}.

                Reglas obligatorias:
                1. Extensión: 150-200 palabras, español neutro, tono directo.
                2. Estructura: período, 3-4 cifras clave, 1-2 riesgos y hasta 3 acciones recomendadas.
                3. Usa solo cifras presentes en el análisis previo; no agregues datos.
                4. Incluye la frase: "Informe de solo lectura: no se modificaron ventas, inventario ni correos."
                5. Prohibido incluir correos, teléfonos, documentos, nombres de clientes, contraseñas,
                   tokens o rutas internas.
                6. Si el consolidado reporta datos insuficientes, dilo explícitamente.
                """,
                "Resumen ejecutivo de 150-200 palabras en Markdown, listo para presentar.",
                List.of(TAREA_CONSOLIDADO, TAREA_ANALISIS)
        );
    }

    private void validarDatos(DatosOperativos datos) {
        if (datos == null || datos.ventas() == null || datos.ventas().isEmpty()) {
            throw new BadRequestException(
                    "No hay ventas confirmadas en el período: el resumen no es generable.");
        }
        BigDecimal tasa = datos.tasaImpuestoPct();
        if (tasa == null || tasa.signum() < 0) {
            throw new BadRequestException("La tasa de impuesto del período es inválida.");
        }

        for (DatosOperativos.VentaDato venta : datos.ventas()) {
            if (venta.total().compareTo(venta.neto().add(venta.impuesto())) != 0) {
                throw new BadRequestException(
                        "Venta " + venta.codigo() + ": el total no coincide con neto + impuesto.");
            }
            BigDecimal tasVenta = venta.tasaImpuestoPct() == null ? tasa : venta.tasaImpuestoPct();
            BigDecimal impuestoEsperado = venta.neto()
                    .multiply(tasVenta)
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
            if (impuestoEsperado.subtract(venta.impuesto()).abs().compareTo(BigDecimal.ONE) > 0) {
                throw new BadRequestException("Venta " + venta.codigo()
                        + ": el impuesto no corresponde a la tasa " + tasVenta.toPlainString() + "%.");
            }
            for (DatosOperativos.ItemDato item : venta.items()) {
                if (item.cantidad() <= 0 || item.precioUnitario().signum() < 0) {
                    throw new BadRequestException("Venta " + venta.codigo()
                            + ": hay un ítem con cantidad o precio inválido.");
                }
            }
        }

        if (datos.productos() != null) {
            for (DatosOperativos.ProductoDato producto : datos.productos()) {
                if (producto.precioCompra().signum() < 0
                        || producto.precioVenta().signum() < 0
                        || producto.stock() < 0) {
                    throw new BadRequestException("Producto " + producto.codigo()
                            + ": precios o stock negativos no permitidos.");
                }
            }
        }
    }

    private void validarSalida(String resumen) {
        if (resumen == null || resumen.isBlank()) {
            throw new BadRequestException("El resumen ejecutivo quedó vacío.");
        }
        if (CORREO.matcher(resumen).find()) {
            throw new BadRequestException("El resumen contiene un correo electrónico y fue descartado.");
        }
        if (CREDENCIAL.matcher(resumen).find()) {
            throw new BadRequestException("El resumen contiene términos de credenciales y fue descartado.");
        }
        int palabras = resumen.trim().split("\\s+").length;
        if (palabras < 150 || palabras > 220) {
            log.warn("Resumen ejecutivo con {} palabras (objetivo 150-200).", palabras);
        }
    }

    private String serializar(DatosOperativos datos) {
        StringBuilder texto = new StringBuilder();
        texto.append("Moneda: COP\n");
        texto.append("Tasa de impuesto (%): ").append(datos.tasaImpuestoPct().toPlainString()).append('\n');
        texto.append("Clientes (agregado, sin datos personales): activos=")
                .append(datos.clientesActivos())
                .append(", recurrentes=").append(datos.clientesRecurrentes())
                .append(", unidades_compradas=").append(datos.unidadesCompradas())
                .append('\n');

        texto.append("Ventas confirmadas:\n");
        for (DatosOperativos.VentaDato venta : datos.ventas()) {
            texto.append("- codigo=").append(venta.codigo())
                    .append(" fecha=").append(venta.fecha())
                    .append(" vendedor=").append(venta.vendedor())
                    .append(" metodo_pago=").append(venta.metodoPago())
                    .append(" tasa_impuesto_pct=").append(
                            venta.tasaImpuestoPct() == null
                                    ? datos.tasaImpuestoPct().toPlainString()
                                    : venta.tasaImpuestoPct().toPlainString())
                    .append(" neto=").append(venta.neto().toPlainString())
                    .append(" impuesto=").append(venta.impuesto().toPlainString())
                    .append(" total=").append(venta.total().toPlainString())
                    .append(" items=");
            for (DatosOperativos.ItemDato item : venta.items()) {
                texto.append(item.codigoProducto()).append(" x").append(item.cantidad())
                        .append(" @").append(item.precioUnitario().toPlainString()).append(' ');
            }
            texto.append('\n');
        }

        texto.append("Productos:\n");
        if (datos.productos() != null) {
            for (DatosOperativos.ProductoDato producto : datos.productos()) {
                texto.append("- codigo=").append(producto.codigo())
                        .append(" categoria=").append(producto.categoria())
                        .append(" precio_compra=").append(producto.precioCompra().toPlainString())
                        .append(" precio_venta=").append(producto.precioVenta().toPlainString())
                        .append(" stock=").append(producto.stock())
                        .append(" ventas=").append(producto.ventas())
                        .append('\n');
            }
        }
        return texto.toString().trim();
    }

    public record Resultado(
            String resumen,
            String consolidado,
            String analisis,
            String proveedor
    ) {
    }

    public record DatosOperativos(
            String periodo,
            BigDecimal tasaImpuestoPct,
            List<VentaDato> ventas,
            List<ProductoDato> productos,
            int clientesActivos,
            int clientesRecurrentes,
            int unidadesCompradas
    ) {

        public record VentaDato(
                long codigo,
                LocalDate fecha,
                String vendedor,
                String metodoPago,
                BigDecimal tasaImpuestoPct,
                BigDecimal neto,
                BigDecimal impuesto,
                BigDecimal total,
                List<ItemDato> items
        ) {
        }

        public record ItemDato(String codigoProducto, int cantidad, BigDecimal precioUnitario) {
        }

        public record ProductoDato(
                String codigo,
                String categoria,
                BigDecimal precioCompra,
                BigDecimal precioVenta,
                int stock,
                int ventas
        ) {
        }
    }
}
