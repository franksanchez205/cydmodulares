package com.cydmodulares.platform.ai.crew;

import com.cydmodulares.platform.ai.llm.LlmClient;
import com.cydmodulares.platform.shared.error.BadRequestException;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ResumenEjecutivoCrewTest {

    private static final String CONSOLIDADO =
            "KPIs del período: neto 3740000, impuesto 710600, total 4450600; ticket promedio 1483533.";
    private static final String ANALISIS =
            "Análisis: 3 de 4 productos por debajo del margen de 40%; stock 0 en el producto 205; "
                    + "concentración en el producto 201.";
    private static final String RESUMEN =
            "Resumen ejecutivo del período: ventas netas por 3.740.000 COP, impuesto de 710.600 COP "
                    + "y total facturado de 4.450.600 COP. El riesgo principal es el quiebre de stock "
                    + "del producto 205 y los márgenes bajo el 40% de referencia. Se recomienda reponer "
                    + "el producto agotado y revisar los precios de los productos con margen bajo. "
                    + "Informe de solo lectura: no se modificaron ventas, inventario ni correos.";

    @Test
    void ejecutaTresTareasEnSecuenciaConContexto() {
        FakeLlm llm = new FakeLlm(true, CONSOLIDADO, ANALISIS, RESUMEN);
        ResumenEjecutivoCrew crew = new ResumenEjecutivoCrew(llm);

        ResumenEjecutivoCrew.Resultado resultado = crew.generar(datos(), "ADMINISTRADOR");

        assertThat(resultado.resumen()).isEqualTo(RESUMEN);
        assertThat(resultado.consolidado()).isEqualTo(CONSOLIDADO);
        assertThat(resultado.analisis()).isEqualTo(ANALISIS);
        assertThat(resultado.proveedor()).isEqualTo("fake");
        assertThat(llm.prompts).hasSize(3);

        assertThat(llm.prompts.get(0))
                .contains("Tasa de impuesto (%): 19")
                .contains("margen de referencia de 40%")
                .contains("codigo=10021");

        assertThat(llm.prompts.get(1))
                .contains("Contexto de tareas previas:")
                .contains("### consolidado")
                .contains(CONSOLIDADO);

        assertThat(llm.prompts.get(2))
                .contains("### consolidado")
                .contains("### analisis")
                .contains(CONSOLIDADO)
                .contains(ANALISIS);
    }

    @Test
    void rechazaPerfilDistintoDeAdministrador() {
        ResumenEjecutivoCrew crew = new ResumenEjecutivoCrew(new FakeLlm(true, CONSOLIDADO, ANALISIS, RESUMEN));

        assertThatThrownBy(() -> crew.generar(datos(), "VENDEDOR"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Administrador");
    }

    @Test
    void rechazaVentaConTotalInconsistente() {
        ResumenEjecutivoCrew crew = new ResumenEjecutivoCrew(new FakeLlm(true, CONSOLIDADO, ANALISIS, RESUMEN));

        assertThatThrownBy(() -> crew.generar(conTotalInvalido(), "ADMINISTRADOR"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("total");
    }

    @Test
    void rechazaResumenConCorreoElectronico() {
        FakeLlm llm = new FakeLlm(true, CONSOLIDADO, ANALISIS, "Escribe a cliente@ejemplo.com para cerrar.");
        ResumenEjecutivoCrew crew = new ResumenEjecutivoCrew(llm);

        assertThatThrownBy(() -> crew.generar(datos(), "ADMINISTRADOR"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("correo");
    }

    @Test
    void rechazaSinProveedorLlmConfigurado() {
        ResumenEjecutivoCrew crew = new ResumenEjecutivoCrew(new FakeLlm(false));

        assertThatThrownBy(() -> crew.generar(datos(), "ADMINISTRADOR"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("LLM");
    }

    private static ResumenEjecutivoCrew.DatosOperativos datos() {
        return new ResumenEjecutivoCrew.DatosOperativos(
                "2026-11-01 a 2026-11-30",
                new BigDecimal("19"),
                List.of(
                        new ResumenEjecutivoCrew.DatosOperativos.VentaDato(
                                10021L, LocalDate.of(2026, 11, 3), "vendedor_a", "Efectivo",
                                new BigDecimal("19"),
                                new BigDecimal("1250000"), new BigDecimal("237500"), new BigDecimal("1487500"),
                                List.of(
                                        new ResumenEjecutivoCrew.DatosOperativos.ItemDato(
                                                "201", 2, new BigDecimal("425000")),
                                        new ResumenEjecutivoCrew.DatosOperativos.ItemDato(
                                                "205", 1, new BigDecimal("400000")))),
                        new ResumenEjecutivoCrew.DatosOperativos.VentaDato(
                                10022L, LocalDate.of(2026, 11, 12), "vendedor_b", "TC-VISA",
                                new BigDecimal("19"),
                                new BigDecimal("960000"), new BigDecimal("182400"), new BigDecimal("1142400"),
                                List.of(new ResumenEjecutivoCrew.DatosOperativos.ItemDato(
                                        "202", 3, new BigDecimal("320000")))),
                        new ResumenEjecutivoCrew.DatosOperativos.VentaDato(
                                10023L, LocalDate.of(2026, 11, 27), "vendedor_a", "TD-MASTERCARD",
                                new BigDecimal("19"),
                                new BigDecimal("1530000"), new BigDecimal("290700"), new BigDecimal("1820700"),
                                List.of(
                                        new ResumenEjecutivoCrew.DatosOperativos.ItemDato(
                                                "201", 2, new BigDecimal("425000")),
                                        new ResumenEjecutivoCrew.DatosOperativos.ItemDato(
                                                "203", 2, new BigDecimal("340000"))))),
                List.of(
                        new ResumenEjecutivoCrew.DatosOperativos.ProductoDato(
                                "201", "Cocinas", new BigDecimal("300000"), new BigDecimal("425000"), 8, 4),
                        new ResumenEjecutivoCrew.DatosOperativos.ProductoDato(
                                "202", "Closets", new BigDecimal("230000"), new BigDecimal("320000"), 2, 3),
                        new ResumenEjecutivoCrew.DatosOperativos.ProductoDato(
                                "203", "Oficina", new BigDecimal("250000"), new BigDecimal("340000"), 5, 2),
                        new ResumenEjecutivoCrew.DatosOperativos.ProductoDato(
                                "205", "Cocinas", new BigDecimal("290000"), new BigDecimal("400000"), 0, 1)),
                18, 7, 10
        );
    }

    private static ResumenEjecutivoCrew.DatosOperativos conTotalInvalido() {
        ResumenEjecutivoCrew.DatosOperativos base = datos();
        List<ResumenEjecutivoCrew.DatosOperativos.VentaDato> ventas = new ArrayList<>(base.ventas());
        ResumenEjecutivoCrew.DatosOperativos.VentaDato original = ventas.get(0);
        ventas.set(0, new ResumenEjecutivoCrew.DatosOperativos.VentaDato(
                original.codigo(), original.fecha(), original.vendedor(), original.metodoPago(),
                original.tasaImpuestoPct(), original.neto(), original.impuesto(),
                new BigDecimal("1"), original.items()));
        return new ResumenEjecutivoCrew.DatosOperativos(
                base.periodo(), base.tasaImpuestoPct(), ventas, base.productos(),
                base.clientesActivos(), base.clientesRecurrentes(), base.unidadesCompradas());
    }

    private static final class FakeLlm implements LlmClient {

        private final List<String> prompts = new ArrayList<>();
        private final List<String> respuestas;
        private final boolean configurado;
        private int siguiente;

        private FakeLlm(boolean configurado, String... respuestas) {
            this.configurado = configurado;
            this.respuestas = List.of(respuestas);
        }

        @Override
        public String completar(String systemPrompt, String userPrompt) {
            prompts.add(userPrompt);
            return respuestas.get(siguiente++);
        }

        @Override
        public String proveedor() {
            return "fake";
        }

        @Override
        public boolean configurado() {
            return configurado;
        }
    }
}
