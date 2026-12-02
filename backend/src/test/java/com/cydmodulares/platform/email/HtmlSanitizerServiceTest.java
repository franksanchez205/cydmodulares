package com.cydmodulares.platform.email;

import com.cydmodulares.platform.email.service.HtmlSanitizerService;
import com.cydmodulares.platform.shared.error.BadRequestException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class HtmlSanitizerServiceTest {

    private final HtmlSanitizerService sanitizer = new HtmlSanitizerService();

    @Test
    void eliminaEtiquetasPeligrosasYConservaFormatoPermitido() {
        String resultado = sanitizer.sanitizar(
                "<p>Hola <strong>mundo</strong></p><script>alert('x')</script>");

        assertThat(resultado).contains("<p>").contains("<strong>mundo</strong>");
        assertThat(resultado).doesNotContain("<script").doesNotContain("alert");
    }

    @Test
    void conservaTextoPlanoSinCambios() {
        String texto = "Cotización de muebles modulares";

        assertThat(sanitizer.sanitizar(texto)).isEqualTo(texto);
    }

    @Test
    void mensajeVacioEsRechazado() {
        assertThatThrownBy(() -> sanitizer.sanitizar("   "))
                .isInstanceOf(BadRequestException.class);
    }
}
