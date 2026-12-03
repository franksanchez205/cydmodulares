package com.cydmodulares.platform.pos.factura.service;

import com.cydmodulares.platform.email.dto.EmailRequest;
import com.cydmodulares.platform.email.dto.EmailResponse;
import com.cydmodulares.platform.email.service.EmailSender;
import com.cydmodulares.platform.email.service.EmailService;
import com.cydmodulares.platform.pos.venta.dto.FacturaEmailRequest;
import com.cydmodulares.platform.pos.venta.dto.VentaResponse;
import com.cydmodulares.platform.pos.venta.service.VentaService;
import org.springframework.stereotype.Service;

import java.util.Base64;
import java.util.List;

@Service
public class FacturaEmailService {

    private final FacturaService facturaService;
    private final VentaService ventaService;
    private final EmailService emailService;

    public FacturaEmailService(
            FacturaService facturaService,
            VentaService ventaService,
            EmailService emailService
    ) {
        this.facturaService = facturaService;
        this.ventaService = ventaService;
        this.emailService = emailService;
    }

    public EmailResponse enviar(Long ventaId, FacturaEmailRequest request, String usuario) {
        VentaResponse venta = ventaService.obtener(ventaId);
        byte[] pdf = facturaService.generar(ventaId);

        String mensaje = request.message() == null || request.message().isBlank()
                ? "Adjuntamos la factura N° " + venta.codigo() + " de CYD Modulares. Gracias por tu compra."
                : request.message().trim();

        EmailRequest correo = new EmailRequest(
                request.to(),
                request.toName(),
                "Factura N° " + venta.codigo() + " - CYD Modulares",
                mensaje
        );

        EmailSender.Adjunto adjunto = new EmailSender.Adjunto(
                "factura-" + venta.codigo() + ".pdf",
                "application/pdf",
                Base64.getEncoder().encodeToString(pdf)
        );

        return emailService.enviar(correo, List.of(adjunto), usuario);
    }
}
