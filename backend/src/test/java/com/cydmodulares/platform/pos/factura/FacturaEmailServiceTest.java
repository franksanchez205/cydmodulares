package com.cydmodulares.platform.pos.factura;

import com.cydmodulares.platform.email.dto.EmailRequest;
import com.cydmodulares.platform.email.dto.EmailResponse;
import com.cydmodulares.platform.email.service.EmailSender;
import com.cydmodulares.platform.email.service.EmailService;
import com.cydmodulares.platform.pos.factura.service.FacturaEmailService;
import com.cydmodulares.platform.pos.factura.service.FacturaService;
import com.cydmodulares.platform.pos.venta.dto.FacturaEmailRequest;
import com.cydmodulares.platform.pos.venta.dto.VentaResponse;
import com.cydmodulares.platform.pos.venta.service.VentaService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FacturaEmailServiceTest {

    private final FacturaService facturaService = mock(FacturaService.class);
    private final VentaService ventaService = mock(VentaService.class);
    private final EmailService emailService = mock(EmailService.class);
    private final FacturaEmailService service =
            new FacturaEmailService(facturaService, ventaService, emailService);

    @Test
    void adjuntaElPdfDeLaFacturaConElAsuntoCorrecto() {
        byte[] pdf = "%PDF-1.4 factura".getBytes(StandardCharsets.UTF_8);
        when(ventaService.obtener(7L)).thenReturn(venta(7L, 10007));
        when(facturaService.generar(7L)).thenReturn(pdf);
        when(emailService.enviar(any(EmailRequest.class), anyList(), eq("admin")))
                .thenReturn(new EmailResponse(true, "Correo enviado correctamente"));

        EmailResponse respuesta = service.enviar(
                7L, new FacturaEmailRequest("cliente@example.com", "Cliente", null), "admin");

        assertThat(respuesta.success()).isTrue();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<EmailSender.Adjunto>> adjuntos = ArgumentCaptor.forClass(List.class);
        ArgumentCaptor<EmailRequest> correo = ArgumentCaptor.forClass(EmailRequest.class);
        verify(emailService).enviar(correo.capture(), adjuntos.capture(), eq("admin"));

        assertThat(correo.getValue().subject()).isEqualTo("Factura N° 10007 - CYD Modulares");
        assertThat(correo.getValue().message()).contains("10007");
        assertThat(adjuntos.getValue()).hasSize(1);
        EmailSender.Adjunto adjunto = adjuntos.getValue().get(0);
        assertThat(adjunto.nombreArchivo()).isEqualTo("factura-10007.pdf");
        assertThat(adjunto.tipoContenido()).isEqualTo("application/pdf");
        assertThat(Base64.getDecoder().decode(adjunto.contenidoBase64())).isEqualTo(pdf);
    }

    @Test
    void respetaElMensajePersonalizado() {
        when(ventaService.obtener(8L)).thenReturn(venta(8L, 10008));
        when(facturaService.generar(8L)).thenReturn(new byte[]{1, 2, 3});
        when(emailService.enviar(any(EmailRequest.class), anyList(), eq("especial")))
                .thenReturn(new EmailResponse(true, "ok"));

        service.enviar(8L, new FacturaEmailRequest("cliente@example.com", "Cliente", "Gracias totales"), "especial");

        ArgumentCaptor<EmailRequest> correo = ArgumentCaptor.forClass(EmailRequest.class);
        verify(emailService).enviar(correo.capture(), anyList(), eq("especial"));
        assertThat(correo.getValue().message()).isEqualTo("Gracias totales");
    }

    private VentaResponse venta(Long id, long codigo) {
        return new VentaResponse(
                id, codigo, 1L, "Cliente", "123", 1L, "admin",
                new java.math.BigDecimal("19"), new java.math.BigDecimal("100"),
                new java.math.BigDecimal("19"), new java.math.BigDecimal("119"),
                "Efectivo", com.cydmodulares.platform.pos.venta.model.EstadoVenta.CONFIRMADA,
                java.time.LocalDateTime.now(), List.of()
        );
    }
}
