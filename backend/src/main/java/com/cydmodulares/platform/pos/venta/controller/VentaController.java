package com.cydmodulares.platform.pos.venta.controller;

import com.cydmodulares.platform.pos.venta.dto.VentaRequest;
import com.cydmodulares.platform.pos.venta.dto.VentaResponse;
import com.cydmodulares.platform.pos.venta.dto.FacturaEmailRequest;
import com.cydmodulares.platform.pos.venta.service.VentaService;
import com.cydmodulares.platform.pos.factura.service.FacturaEmailService;
import com.cydmodulares.platform.pos.factura.service.FacturaService;
import com.cydmodulares.platform.email.dto.EmailResponse;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/ventas")
public class VentaController {

    private final VentaService ventaService;
    private final FacturaService facturaService;
    private final FacturaEmailService facturaEmailService;

    public VentaController(
            VentaService ventaService,
            FacturaService facturaService,
            FacturaEmailService facturaEmailService
    ) {
        this.ventaService = ventaService;
        this.facturaService = facturaService;
        this.facturaEmailService = facturaEmailService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'VENDEDOR')")
    public ResponseEntity<List<VentaResponse>> listar(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicial,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFinal
    ) {
        return ResponseEntity.ok(ventaService.listar(fechaInicial, fechaFinal));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'VENDEDOR')")
    public ResponseEntity<VentaResponse> obtener(@PathVariable Long id) {
        return ResponseEntity.ok(ventaService.obtener(id));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'VENDEDOR')")
    public ResponseEntity<VentaResponse> crear(@Valid @RequestBody VentaRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ventaService.crear(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ResponseEntity<VentaResponse> actualizar(
            @PathVariable Long id,
            @Valid @RequestBody VentaRequest request
    ) {
        return ResponseEntity.ok(ventaService.actualizar(id, request));
    }

    @PostMapping("/{id}/anular")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ResponseEntity<VentaResponse> anular(@PathVariable Long id) {
        return ResponseEntity.ok(ventaService.anular(id));
    }

    @GetMapping(value = "/{id}/factura", produces = MediaType.APPLICATION_PDF_VALUE)
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'VENDEDOR')")
    public ResponseEntity<byte[]> factura(@PathVariable Long id) {
        byte[] pdf = facturaService.generar(id);
        VentaResponse venta = ventaService.obtener(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"factura-" + venta.codigo() + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    @PostMapping("/{id}/factura/email")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ResponseEntity<EmailResponse> enviarFactura(
            @PathVariable Long id,
            @Valid @RequestBody FacturaEmailRequest request,
            org.springframework.security.core.Authentication authentication
    ) {
        return ResponseEntity.ok(facturaEmailService.enviar(id, request, authentication.getName()));
    }
}
