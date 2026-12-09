package com.cydmodulares.platform.ai.controller;

import com.cydmodulares.platform.ai.chat.dto.ChatRequest;
import com.cydmodulares.platform.ai.chat.dto.ChatResponse;
import com.cydmodulares.platform.ai.crew.ResumenEjecutivoCrew;
import com.cydmodulares.platform.ai.crew.ResumenOperativoService;
import com.cydmodulares.platform.ai.dto.ResumenEjecutivoRequest;
import com.cydmodulares.platform.ai.dto.ResumenEjecutivoResponse;
import com.cydmodulares.platform.ai.model.AiQueryLog;
import com.cydmodulares.platform.ai.repository.AiQueryLogRepository;
import com.cydmodulares.platform.ai.service.AssistantService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/agente")
public class AssistantController {

    private final AssistantService assistantService;
    private final ResumenOperativoService resumenOperativoService;
    private final ResumenEjecutivoCrew resumenEjecutivoCrew;
    private final AiQueryLogRepository logRepository;

    public AssistantController(
            AssistantService assistantService,
            ResumenOperativoService resumenOperativoService,
            ResumenEjecutivoCrew resumenEjecutivoCrew,
            AiQueryLogRepository logRepository
    ) {
        this.assistantService = assistantService;
        this.resumenOperativoService = resumenOperativoService;
        this.resumenEjecutivoCrew = resumenEjecutivoCrew;
        this.logRepository = logRepository;
    }

    @PostMapping("/chat")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ESPECIAL', 'VENDEDOR')")
    public ResponseEntity<ChatResponse> chat(
            @Valid @RequestBody ChatRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(assistantService.responder(request, authentication));
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> salud() {
        return ResponseEntity.ok(Map.of("status", "ok"));
    }

    @PostMapping("/resumen-ejecutivo")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ResponseEntity<ResumenEjecutivoResponse> resumenEjecutivo(
            @Valid @RequestBody ResumenEjecutivoRequest request,
            Authentication authentication
    ) {
        ResumenEjecutivoCrew.DatosOperativos datos =
                resumenOperativoService.cargar(request.desde(), request.hasta());
        String perfil = perfil(authentication);
        ResumenEjecutivoCrew.Resultado resultado = resumenEjecutivoCrew.generar(datos, perfil);

        logRepository.save(new AiQueryLog(
                "Resumen ejecutivo " + datos.periodo(),
                resultado.resumen(),
                resultado.proveedor(),
                false,
                0,
                perfil,
                authentication == null ? "anonimo" : authentication.getName()
        ));

        return ResponseEntity.ok(new ResumenEjecutivoResponse(
                datos.periodo(),
                resultado.resumen(),
                resultado.consolidado(),
                resultado.analisis(),
                resultado.proveedor()
        ));
    }

    @GetMapping("/logs")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ResponseEntity<List<AiQueryLog>> historial() {
        return ResponseEntity.ok(logRepository.findTop50ByOrderByFechaCreacionDesc());
    }

    private String perfil(Authentication authentication) {
        if (authentication == null) {
            return "ANONIMO";
        }
        return authentication.getAuthorities().stream()
                .map(autoridad -> autoridad.getAuthority())
                .filter(nombre -> nombre.startsWith("ROLE_"))
                .map(nombre -> nombre.substring("ROLE_".length()))
                .findFirst()
                .orElse("ANONIMO");
    }
}
