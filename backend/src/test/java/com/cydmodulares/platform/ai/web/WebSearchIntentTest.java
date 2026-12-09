package com.cydmodulares.platform.ai.web;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class WebSearchIntentTest {

    private final WebSearchIntent intent = new WebSearchIntent();

    @Test
    void detectaSolicitudExplicitaDeWeb() {
        assertThat(intent.solicitada("busca en internet tendencias de muebles")).isTrue();
        assertThat(intent.solicitada("consulta en la web sobre el IVA en Colombia")).isTrue();
        assertThat(intent.solicitada("Busca en la web normas de muebles")).isTrue();
        assertThat(intent.solicitada("investiga en internet ferias de diseño")).isTrue();
    }

    @Test
    void noDetectaSolicitudCuandoNoSeIndica() {
        assertThat(intent.solicitada("¿Cómo se calcula el impuesto de una venta?")).isFalse();
        assertThat(intent.solicitada("Muéstrame las ventas del mes")).isFalse();
    }

    @Test
    void limpiaLaConsultaParaEnviarSoloElTema() {
        assertThat(intent.consulta("Busca en la web sobre muebles modulares"))
                .isEqualTo("muebles modulares");
        assertThat(intent.consulta("consulta en internet el IVA en Colombia"))
                .isEqualTo("el IVA en Colombia");
    }

    @Test
    void detectaDatosPersonales() {
        assertThat(intent.contieneDatosPersonales("busca cliente@ejemplo.com")).isTrue();
        assertThat(intent.contieneDatosPersonales("busca el celular 301 234 5678")).isTrue();
        assertThat(intent.contieneDatosPersonales("busca muebles modulares 2026")).isFalse();
    }
}
